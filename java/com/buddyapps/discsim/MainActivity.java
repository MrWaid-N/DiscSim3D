package com.buddyapps.discsim;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AutoCompleteTextView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Standalone test bench for the 3D flight simulator. Not connected to DiscFlight. */
public class MainActivity extends Activity {
    private static final class Entry {
        String brand,name;double speed,glide,turn,fade;
        String label() { return brand+" "+name; }
    }

    private final ArrayList<Entry> catalog=new ArrayList<>();
    private Entry disc;
    private SimView view;
    private TextView readout;
    private final FlightSim.Throw th=new FlightSim.Throw();
    private double weight=175;
    private final DiscParams.Tuning tuning=new DiscParams.Tuning();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private FlightSim.Result result;
    private double slowMo=1;
    private Runnable animation;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        loadCatalog();
        disc=find("Discmania","Drop");
        if(disc==null)disc=catalog.get(0);
        th.mph=47;th.launchDeg=6;

        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF7F9FB);
        view=new SimView(this);
        root.addView(view,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(330)));

        ScrollView scroll=new ScrollView(this);
        LinearLayout form=new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(14),dp(8),dp(14),dp(24));
        scroll.addView(form);
        root.addView(scroll,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,0,1));

        readout=new TextView(this);
        readout.setTextSize(15);readout.setTextColor(0xFF1A1A1A);readout.setTypeface(null,Typeface.BOLD);
        readout.setPadding(0,dp(4),0,dp(6));
        form.addView(readout);

        final AutoCompleteTextView search=new AutoCompleteTextView(this);
        search.setHint("Search a disc (e.g. Buzzz, Destroyer)");
        search.setSingleLine(true);
        ArrayList<String> labels=new ArrayList<>();
        for(Entry e:catalog)labels.add(e.label()+"  "+fmt(e.speed)+"/"+fmt(e.glide)+"/"+fmt(e.turn)+"/"+fmt(e.fade));
        search.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_dropdown_item_1line,labels));
        search.setThreshold(1);
        search.setOnItemClickListener((p,v,pos,id)->{
            String chosen=(String)p.getItemAtPosition(pos);
            for(Entry e:catalog)
                if(chosen.startsWith(e.label()+"  ")){disc=e;break;}
            search.setText(disc.label());
            search.clearFocus();
            run();
        });
        form.addView(search);

        LinearLayout buttons=new LinearLayout(this);
        buttons.addView(button("Replay",v->play(1)),weight1());
        buttons.addView(button("Slow-mo",v->play(.25)),weight1());
        buttons.addView(button("Behind",v->view.setCamera(180,14)),weight1());
        buttons.addView(button("Side",v->view.setCamera(90,10)),weight1());
        buttons.addView(button("Top",v->view.setCamera(180,88)),weight1());
        form.addView(buttons);

        slider(form,"Sideways zoom (× — shows turn and fade)",1,10,1,4,v->view.setLateralScale(v));
        slider(form,"Arm speed (mph)",20,90,1,th.mph,v->{th.mph=v;run();});
        slider(form,"Hyzer (+) / anhyzer (−) angle (°)",-35,35,1,0,v->{th.hyzerDeg=v;run();});
        slider(form,"Nose angle vs level flight (°, + = nose up)",-10,10,.5,0,v->{th.noseDeg=v;run();});
        slider(form,"Launch angle (°)",-2,20,.5,th.launchDeg,v->{th.launchDeg=v;run();});
        slider(form,"Spin (RPM; 0 = automatic ≈ 10 × mph; low 200, pro 1000+)",0,1500,25,0,v->{th.spinRps=v>0?Math.max(v,150)/60.0:0;run();});
        slider(form,"Wind (mph)",0,30,1,0,v->{th.windMph=v;run();});
        slider(form,"Wind from (° — 0 head, 90 right, 180 tail)",0,360,5,0,v->{th.windFromDeg=v;run();});
        slider(form,"Elevation (ft)",0,10000,250,th.elevationFt,v->{th.elevationFt=v;run();});
        slider(form,"Temperature (°F)",20,105,1,th.temperatureF,v->{th.temperatureF=v;run();});
        slider(form,"Disc weight (g)",130,180,1,weight,v->{weight=v;run();});
        slider(form,"Release height (m)",.5,2,.1,th.releaseHeightM,v->{th.releaseHeightM=v;run();});

        final Button hand=button("Right-hand backhand",null);
        hand.setOnClickListener(v->{
            th.leftHanded=!th.leftHanded;
            hand.setText(th.leftHanded?"Left-hand backhand":"Right-hand backhand");
            run();
        });
        form.addView(hand,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(48)));

        TextView note=new TextView(this);
        note.setText("Test bench: a six-degree-of-freedom model (lift, drag, pitching and rolling moments, spin) whose coefficients are fitted to DiscFlight's current estimates. It is an approximation, not measured disc data. Wind and elevation change the air forces directly.");
        note.setTextSize(12);note.setTextColor(0xFF607D8B);note.setPadding(0,dp(12),0,0);
        form.addView(note);

        setContentView(root);
        run();
    }

    private LinearLayout.LayoutParams weight1() {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(44),1);
        p.rightMargin=dp(3);
        return p;
    }

    private Button button(String text,View.OnClickListener l) {
        Button b=new Button(this);
        b.setText(text);b.setAllCaps(false);b.setTextSize(12);b.setPadding(0,0,0,0);
        if(l!=null)b.setOnClickListener(l);
        return b;
    }

    private interface Change { void on(double value); }

    private void slider(LinearLayout form,String label,final double min,final double max,final double step,double initial,final Change change) {
        final TextView t=new TextView(this);
        t.setTextSize(13);t.setTextColor(0xFF37474F);t.setPadding(0,dp(10),0,0);
        SeekBar bar=new SeekBar(this);
        bar.setMax((int)Math.round((max-min)/step));
        bar.setProgress((int)Math.round((initial-min)/step));
        final String name=label;
        t.setText(name+":  "+fmt(initial));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s,int progress,boolean user) {
                double v=min+progress*step;
                t.setText(name+":  "+fmt(v));
                if(user)change.on(v);
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        form.addView(t);
        form.addView(bar);
    }

    private String fmt(double v) {
        return v==Math.rint(v)?String.valueOf((long)v):String.format(Locale.US,"%.1f",v);
    }

    private void run() {
        DiscParams p=DiscParams.fromFlightNumbers(disc.speed,disc.glide,disc.turn,disc.fade,weight,tuning);
        result=FlightSim.simulate(p,th);
        view.setResult(result,th.leftHanded);
        String side=Math.abs(result.lateralFeet)<2?"straight":String.format(Locale.US,"%.0f ft %s",Math.abs(result.lateralFeet),result.lateralFeet>0?"right":"left");
        readout.setText(String.format(Locale.US,"%s  %s/%s/%s/%s\n%.0f ft carry · turns %.0f ft right at %.0f ft · finishes %s · %.1f s in the air · apex %.0f ft · lands at %.0f mph",
            disc.label(),fmt(disc.speed),fmt(disc.glide),fmt(disc.turn),fmt(disc.fade),
            result.carryFeet,result.turnFeet,result.turnAtFeet,side,result.hangTimeS,result.apexFeet,result.landingSpeedMph));
        play(1);
    }

    private void play(final double rate) {
        slowMo=rate;
        if(animation!=null)handler.removeCallbacks(animation);
        if(result==null)return;
        final long start=System.nanoTime();
        final double total=result.hangTimeS;
        animation=new Runnable() {
            public void run() {
                double t=(System.nanoTime()-start)/1e9*slowMo;
                if(t>=total){view.setPlayTime(total);return;}
                view.setPlayTime(t);
                handler.postDelayed(this,16);
            }
        };
        animation.run();
    }

    private void loadCatalog() {
        try(BufferedReader r=new BufferedReader(new InputStreamReader(getAssets().open("discs.txt"),"UTF-8"))) {
            String line;
            while((line=r.readLine())!=null) {
                String[] p=line.split("\\|");
                if(p.length!=7)continue;
                try {
                    Entry e=new Entry();
                    e.brand=p[0];e.name=p[1];
                    e.speed=Double.parseDouble(p[2]);e.glide=Double.parseDouble(p[3]);
                    e.turn=Double.parseDouble(p[4]);e.fade=Double.parseDouble(p[5]);
                    catalog.add(e);
                } catch(NumberFormatException ignored) {}
            }
        } catch(java.io.IOException ignored) {}
        if(catalog.isEmpty()) {
            Entry e=new Entry();e.brand="Generic";e.name="Driver";e.speed=12;e.glide=5;e.turn=-1;e.fade=3;catalog.add(e);
        }
    }

    private Entry find(String brand,String name) {
        for(Entry e:catalog)if(e.brand.equalsIgnoreCase(brand)&&e.name.equalsIgnoreCase(name))return e;
        return null;
    }

    private int dp(int v) { return Math.round(v*getResources().getDisplayMetrics().density); }
}
