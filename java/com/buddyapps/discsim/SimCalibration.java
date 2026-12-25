package com.buddyapps.discsim;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Fits DiscParams.Tuning so simulated carry and lateral finish match target values.
 * Targets are supplied by the caller (for example the app's existing estimates, later real throws).
 */
public final class SimCalibration {
    private SimCalibration() {}

    public static final class Target {
        public final double speed,glide,turn,fade,weight,mph,carryFeet,lateralFeet;
        public double finalLateral=Double.NaN;
        public double[] shape;   // lateral feet (right positive) at SHAPE_AT fractions of carry
        public final boolean weightedLateral;
        public Target(double speed,double glide,double turn,double fade,double weight,double mph,double carryFeet,double lateralFeet) {
            this.speed=speed;this.glide=glide;this.turn=turn;this.fade=fade;this.weight=weight;this.mph=mph;
            this.carryFeet=carryFeet;this.lateralFeet=lateralFeet;this.weightedLateral=true;
        }
    }

    public static final double[] SHAPE_AT={.35,.6,.8};

    /** Lateral position (feet, right positive) when the disc has covered the given fraction of its carry. */
    public static double lateralAt(FlightSim.Result r,double fraction) {
        double x=r.carryFeet*fraction*.3048;
        for(FlightSim.Sample s:r.samples)if(s.position.x>=x)return -s.position.y/.3048;
        return -r.last().position.y/.3048;
    }

    public static final String[] NAMES={"cdBase","cdSpeedSlope","clBase","clGlideSlope","clAlpha","turnGain","turnExp","cmAlphaBase","fadeGain","crSpin","turnSat","fadeExp","fadeStart","powerExp","rollDamp","pitchDamp"};

    public static double[] toVector(DiscParams.Tuning t) {
        return new double[]{t.cdBase,t.cdSpeedSlope,t.clBase,t.clGlideSlope,t.clAlpha,t.turnGain,t.turnExp,t.cmAlphaBase,t.fadeGain,t.crSpin,t.turnSat,t.fadeExp,t.fadeStart,t.powerExp,t.rollDamp,t.pitchDamp};
    }

    public static DiscParams.Tuning fromVector(double[] v) {
        DiscParams.Tuning t=new DiscParams.Tuning();
        t.cdBase=v[0];t.cdSpeedSlope=v[1];t.clBase=v[2];t.clGlideSlope=v[3];t.clAlpha=v[4];
        t.turnGain=v[5];t.turnExp=Math.max(0,Math.min(12,v[6]));t.cmAlphaBase=Math.max(0,v[7]);t.fadeGain=v[8];t.crSpin=v[9];
        t.turnSat=Math.max(.8,v[10]);t.fadeExp=Math.max(.3,Math.min(8,v[11]));t.fadeStart=Math.max(.55,Math.min(1,v[12]));
        t.powerExp=Math.max(0,Math.min(6,v[13]));t.rollDamp=Math.min(0,v[14]);t.pitchDamp=Math.min(0,v[15]);
        return t;
    }

    public static double error(DiscParams.Tuning t,List<Target> targets,double elevationFt) {
        double sum=0;
        for(Target g:targets) {
            DiscParams p=DiscParams.fromFlightNumbers(g.speed,g.glide,g.turn,g.fade,g.weight,t);
            FlightSim.Throw th=new FlightSim.Throw();
            th.mph=g.mph;th.elevationFt=elevationFt;
            FlightSim.Result r=FlightSim.simulate(p,th);
            double dc=(r.carryFeet-g.carryFeet)/20.0,dl=(r.lateralFeet-(Double.isNaN(g.finalLateral)?g.lateralFeet:g.finalLateral))/10.0;
            sum+=dc*dc+dl*dl;
            if(g.shape!=null) {
                for(int k=0;k<SHAPE_AT.length;k++) {
                    double dt=(lateralAt(r,SHAPE_AT[k])-g.shape[k])/5.0;
                    sum+=dt*dt;
                }
            }
            // a driver should hang in the air roughly 3.5-6.5 s
            if(g.speed>=9) {
                double h=r.hangTimeS;
                if(h<3.5)sum+=(3.5-h)*(3.5-h)*4;
                if(h>6.5)sum+=(h-6.5)*(h-6.5)*4;
            }
        }
        return sum/targets.size();
    }

    /** Random-restart coordinate search; deterministic for a given seed. */
    public static boolean[] FREE=null;

    public static double[] fit(double[] start,List<Target> targets,double elevationFt,int rounds,long seed) {
        Random rng=new Random(seed);
        double[] best=start.clone();
        double bestErr=error(fromVector(best),targets,elevationFt);
        double step=.35;
        for(int round=0;round<rounds;round++) {
            boolean improved=false;
            for(int i=0;i<best.length;i++) {
                if(FREE!=null&&!FREE[i])continue;
                for(int dir=-1;dir<=1;dir+=2) {
                    double[] cand=best.clone();
                    double scale=step*(.5+rng.nextDouble());
                    cand[i]=best[i]*(1+dir*scale);
                    if(Math.abs(best[i])<1e-6)cand[i]=dir*scale*.01;
                    double e=error(fromVector(cand),targets,elevationFt);
                    if(e<bestErr){bestErr=e;best=cand;improved=true;}
                }
            }
            if(!improved)step*=.7;
        }
        return best;
    }
}
