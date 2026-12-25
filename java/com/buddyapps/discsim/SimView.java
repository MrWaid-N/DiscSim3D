package com.buddyapps.discsim;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;
import java.util.Locale;

/** Orbitable 3D view of a simulated flight, drawn with plain Canvas projection (no GL, no libraries). */
public class SimView extends View {
    private static final double FT=.3048;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private FlightSim.Result result;
    private double yawDeg=200,pitchDeg=22,distance=120,playTime=0;
    private double targetX=40,targetY=0,targetZ=2;
    private float lastX,lastY,lastDist;
    private int pointers;
    private boolean leftHanded;
    private double lateralScale=4;
    private boolean scaleOn=true;

    public SimView(Context context) { super(context);setBackgroundColor(0xFFEAF1F7); }

    public void setResult(FlightSim.Result r,boolean left) {
        result=r;leftHanded=left;playTime=r.hangTimeS;
        FlightSim.Sample end=r.last();
        targetX=end.position.x*.5;targetY=end.position.y*.5*lateralScale;targetZ=Math.max(2,r.apexFeet*FT*.4);
        double span=Math.max(40,Math.max(end.position.x,Math.abs(end.position.y)*lateralScale*3));
        distance=span*1.25;
        invalidate();
    }

    /** Sideways distances are drawn this many times larger than downrange ones so turn and fade are easy to see. */
    public void setLateralScale(double k) {
        lateralScale=k;
        if(result!=null)setResult(result,leftHanded);
    }

    public void setPlayTime(double t) { playTime=t;invalidate(); }

    public void setCamera(double yaw,double pitch) { yawDeg=yaw;pitchDeg=pitch;invalidate(); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
        pointers=e.getPointerCount();
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: lastX=e.getX();lastY=e.getY();break;
            case MotionEvent.ACTION_POINTER_DOWN: lastDist=spread(e);break;
            case MotionEvent.ACTION_MOVE:
                if(pointers>=2) {
                    float d=spread(e);
                    if(lastDist>0)distance=Math.max(15,Math.min(900,distance*lastDist/d));
                    lastDist=d;
                } else {
                    yawDeg-=(e.getX()-lastX)*.4;
                    pitchDeg=Math.max(3,Math.min(88,pitchDeg+(e.getY()-lastY)*.3));
                    lastX=e.getX();lastY=e.getY();
                }
                invalidate();break;
            case MotionEvent.ACTION_POINTER_UP: lastX=e.getX();lastY=e.getY();lastDist=0;break;
        }
        return true;
    }

    private float spread(MotionEvent e) {
        float dx=e.getX(0)-e.getX(1),dy=e.getY(0)-e.getY(1);
        return (float)Math.sqrt(dx*dx+dy*dy);
    }

    // Camera basis for the current orbit.
    private double ex,ey,ez,fx,fy,fz,rx,ry,rz,ux,uy,uz,focal,cx,cy;

    private void setupCamera() {
        double yaw=Math.toRadians(yawDeg),pitch=Math.toRadians(pitchDeg);
        ex=targetX+distance*Math.cos(pitch)*Math.cos(yaw);
        ey=targetY+distance*Math.cos(pitch)*Math.sin(yaw);
        ez=targetZ+distance*Math.sin(pitch);
        Vec3 f=new Vec3(targetX-ex,targetY-ey,targetZ-ez).normalized();
        Vec3 r=f.cross(new Vec3(0,0,1)).normalized();
        Vec3 u=r.cross(f);
        fx=f.x;fy=f.y;fz=f.z;rx=r.x;ry=r.y;rz=r.z;ux=u.x;uy=u.y;uz=u.z;
        focal=getHeight()*1.15;cx=getWidth()/2.0;cy=getHeight()*.52;
    }

    private final float[] out=new float[3];

    private boolean project(double x,double y,double z) {
        double dx=x-ex,dy=(scaleOn?y*lateralScale:y)-ey,dz=z-ez;
        double zc=dx*fx+dy*fy+dz*fz;
        if(zc<1)return false;
        out[0]=(float)(cx+(dx*rx+dy*ry+dz*rz)/zc*focal);
        out[1]=(float)(cy-(dx*ux+dy*uy+dz*uz)/zc*focal);
        out[2]=(float)zc;
        return true;
    }

    private void line(Canvas c,double x1,double y1,double z1,double x2,double y2,double z2) {
        if(!project(x1,y1,z1))return;
        float a=out[0],b=out[1];
        if(!project(x2,y2,z2))return;
        c.drawLine(a,b,out[0],out[1],paint);
    }

    @Override protected void onDraw(Canvas c) {
        setupCamera();
        paint.setStyle(Paint.Style.FILL);paint.setColor(0xFFDDEBD3);
        drawGround(c);
        if(result==null)return;
        drawPath(c);
        drawDisc(c);
        drawHud(c);
    }

    private void drawGround(Canvas c) {
        double maxX=result==null?300*FT:Math.max(100*FT,result.last().position.x+40*FT);
        maxX=Math.ceil(maxX/(50*FT))*50*FT;
        double halfWidth=Math.max(60*FT,maxX*.35);
        paint.setStyle(Paint.Style.FILL);paint.setColor(0xFFD5E8CB);
        Path ground=new Path();
        double[][] corners={{-10*FT,-halfWidth},{maxX,-halfWidth},{maxX,halfWidth},{-10*FT,halfWidth}};
        boolean ok=true;
        for(int i=0;i<4;i++) {
            if(!project(corners[i][0],corners[i][1],0)){ok=false;break;}
            if(i==0)ground.moveTo(out[0],out[1]);else ground.lineTo(out[0],out[1]);
        }
        if(ok){ground.close();c.drawPath(ground,paint);}
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.5f);
        paint.setTextSize(getHeight()*.028f);
        for(double x=0;x<=maxX+1;x+=25*FT) {
            boolean major=Math.round(x/FT)%100==0;
            paint.setColor(major?0xFF6E8B5E:0xFFB5CBA8);paint.setStrokeWidth(major?2.5f:1.2f);
            line(c,x,-halfWidth,0,x,halfWidth,0);
            if(major&&project(x,-halfWidth,0)) {
                paint.setStyle(Paint.Style.FILL);paint.setColor(0xFF33502A);
                c.drawText((int)Math.round(x/FT)+" ft",out[0]+6,out[1]-4,paint);
                paint.setStyle(Paint.Style.STROKE);
            }
        }
        paint.setColor(0xFF9DB88F);paint.setStrokeWidth(1.2f);
        for(double y=-halfWidth;y<=halfWidth+1;y+=25*FT) line(c,0,y,0,maxX,y,0);
        paint.setColor(0xFF4F6F44);paint.setStrokeWidth(2.5f);
        line(c,0,0,0,maxX,0,0);
        // tee pad
        paint.setStyle(Paint.Style.FILL);paint.setColor(0xFF7A7A7A);
        if(project(0,0,0))c.drawCircle(out[0],out[1],(float)Math.max(4,focal*.6/Math.max(1,out[2])),paint);
    }

    private void drawPath(Canvas c) {
        List<FlightSim.Sample> s=result.samples;
        int[] colors={0xFFE53935,0xFFFB8C00,0xFFFDD835};
        paint.setStyle(Paint.Style.STROKE);
        for(int i=1;i<s.size();i++) {
            FlightSim.Sample a=s.get(i-1),b=s.get(i);
            if(a.t>playTime)break;
            double f=b.t/Math.max(.1,result.hangTimeS);
            int col=f<.35?colors[0]:f<.7?colors[1]:colors[2];
            // shadow on the ground
            paint.setColor(0x44000000);paint.setStrokeWidth(3);
            line(c,a.position.x,a.position.y,0,b.position.x,b.position.y,0);
            paint.setColor(col);paint.setStrokeWidth(5);
            line(c,a.position.x,a.position.y,a.position.z,b.position.x,b.position.y,b.position.z);
        }
        // landing label
        FlightSim.Sample end=result.last();
        if(playTime>=end.t-.01&&project(end.position.x,end.position.y,0)) {
            paint.setStyle(Paint.Style.FILL);paint.setColor(0xFF1A1A1A);
            paint.setTextSize(getHeight()*.034f);
            c.drawText(String.format(Locale.US,"%.0f ft",result.carryFeet),out[0]+10,out[1]-10,paint);
            paint.setColor(0xFFE53935);c.drawCircle(out[0],out[1],7,paint);
        }
    }

    private FlightSim.Sample sampleAt(double t) {
        List<FlightSim.Sample> s=result.samples;
        FlightSim.Sample best=s.get(0);
        for(FlightSim.Sample x:s) {if(x.t<=t)best=x;else break;}
        return best;
    }

    private void drawDisc(Canvas c) {
        FlightSim.Sample s=sampleAt(playTime);
        Vec3 n=s.normal,f=s.forward;
        scaleOn=false;
        Vec3 centre=new Vec3(s.position.x,s.position.y*lateralScale,s.position.z);
        // Disc drawn about 5x life size so tilt is visible.
        double radius=.1055*5;
        Vec3 e1=f.sub(n.scale(f.dot(n))).normalized();
        Vec3 e2=n.cross(e1);
        double spinAngle=playTime*s.spinRps*2*Math.PI*.05;
        Path rim=new Path(),top=new Path();
        boolean ok=true;
        int steps=28;
        for(int i=0;i<=steps&&ok;i++) {
            double a=i*2*Math.PI/steps;
            Vec3 p=centre.add(e1.scale(Math.cos(a)*radius)).add(e2.scale(Math.sin(a)*radius));
            if(!project(p.x,p.y,p.z)){ok=false;break;}
            if(i==0)rim.moveTo(out[0],out[1]);else rim.lineTo(out[0],out[1]);
        }
        if(!ok){scaleOn=true;return;}
        rim.close();
        paint.setStyle(Paint.Style.FILL);paint.setColor(0xCC3949AB);c.drawPath(rim,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3);paint.setColor(0xFF1A237E);c.drawPath(rim,paint);
        // a stripe shows the spin and which way is "up"
        Vec3 tip=centre.add(e1.scale(Math.cos(spinAngle)*radius)).add(e2.scale(Math.sin(spinAngle)*radius));
        Vec3 up=centre.add(n.scale(radius*.6));
        paint.setColor(0xFFFFFFFF);paint.setStrokeWidth(3);
        line(c,centre.x,centre.y,centre.z,tip.x,tip.y,tip.z);
        paint.setColor(0xFF1A237E);
        line(c,centre.x,centre.y,centre.z,up.x,up.y,up.z);
        // drop line to the ground
        paint.setColor(0x55000000);paint.setStrokeWidth(2);
        line(c,centre.x,centre.y,centre.z,centre.x,centre.y,0);
        scaleOn=true;
    }

    private void drawHud(Canvas c) {
        FlightSim.Sample s=sampleAt(playTime);
        paint.setStyle(Paint.Style.FILL);paint.setColor(0xFF1A1A1A);
        paint.setTextSize(getHeight()*.032f);
        String l1=String.format(Locale.US,"%.1fs   %.0f ft out   %.0f ft high   %.0f mph",s.t,s.position.x/FT,s.position.z/FT,s.speed/.44704);
        c.drawText(l1,16,getHeight()*.05f,paint);
        String side=Math.abs(s.position.y)<.3?"on line":String.format(Locale.US,"%.0f ft %s",Math.abs(s.position.y)/FT,s.position.y<0?"right":"left");
        c.drawText(side+"   angle of attack "+String.format(Locale.US,"%.0f°",s.alphaDeg),16,getHeight()*.095f,paint);
        paint.setColor(0xFF607D8B);paint.setTextSize(getHeight()*.026f);
        c.drawText("Drag to orbit • pinch to zoom • sideways ×"+(int)lateralScale+" • "+(leftHanded?"left":"right")+"-hand",16,getHeight()-12,paint);
    }
}
