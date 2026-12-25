package com.buddyapps.discsim;

import java.util.ArrayList;
import java.util.List;

/** Six-degree-of-freedom disc flight: position, velocity, orientation and spin, integrated with RK4. */
public final class FlightSim {
    private FlightSim() {}

    /** What the thrower and the weather supply. */
    public static final class Throw {
        public double mph=50,hyzerDeg=0,noseDeg=0  /* offset from the level-flight angle of attack */,launchDeg=6,spinRps=0,releaseHeightM=1.2;
        public boolean leftHanded=false;
        public double windMph=0,windFromDeg=0;   // wind speed; 0 deg = headwind, 90 = from the thrower's right
        public double elevationFt=750,temperatureF=70;
    }

    /** One point of the trajectory. normal is the disc's spin axis (up through the top of the disc). */
    public static final class Sample {
        public final double t;
        public final Vec3 position,normal,forward;
        public final double speed,spinRps,alphaDeg;
        Sample(double t,Vec3 position,Vec3 normal,Vec3 forward,double speed,double spinRps,double alphaDeg) {
            this.t=t;this.position=position;this.normal=normal;this.forward=forward;
            this.speed=speed;this.spinRps=spinRps;this.alphaDeg=alphaDeg;
        }
    }

    public static final class Result {
        public final List<Sample> samples=new ArrayList<>();
        public double carryFeet,lateralFeet,hangTimeS,apexFeet,landingSpeedMph;
        /** Furthest the path gets to the thrower's right (the turn), and how far downrange that happens. */
        public double turnFeet,turnAtFeet;
        /** Positive lateral = to the thrower's right, negative = left. */
        public Sample last() { return samples.get(samples.size()-1); }
    }

    public static double airDensity(double elevationFt,double temperatureF) {
        double h=elevationFt*.3048,tK=(temperatureF-32)/1.8+273.15;
        double pressure=101325*Math.pow(1-2.25577e-5*h,5.25588);
        return pressure/(287.05*tK);
    }

    static final double G=9.80665;
    static final double DT=.004;

    // State layout: pos(0-2) vel(3-5) R row-major(6-14) omega in body frame (15-17).
    private static double[] initial(DiscParams d,Throw th,double rho) {
        double v=th.mph*.44704;
        double gamma=Math.toRadians(th.launchDeg);
        double phi=gamma+d.trimAlpha(v,rho)+Math.toRadians(th.noseDeg);   // disc pitched nose-up by phi
        double hyzer=Math.toRadians(th.hyzerDeg);
        Vec3 dir=new Vec3(Math.cos(gamma),0,Math.sin(gamma));
        double[][] rPitch=rotation(new Vec3(0,1,0),-phi);
        double[][] rHyzer=rotation(dir,-hyzer);
        double[][] r=multiply(rHyzer,rPitch);
        double rps=th.spinRps>0?th.spinRps:autoSpin(th.mph);
        double[] s=new double[18];
        s[2]=th.releaseHeightM;
        s[3]=dir.x*v;s[4]=dir.y*v;s[5]=dir.z*v;
        for(int i=0;i<3;i++)for(int j=0;j<3;j++)s[6+i*3+j]=r[i][j];
        s[17]=-2*Math.PI*rps;   // clockwise seen from above: a right-handed backhand
        return s;
    }

    /** Typical rev/s of a backhand: it scales with arm speed. */
    public static double autoSpin(double mph) { return Math.max(3,mph*.16); }

    static double[][] rotation(Vec3 axis,double angle) {
        Vec3 a=axis.normalized();
        double c=Math.cos(angle),s=Math.sin(angle),t=1-c;
        return new double[][] {
            {t*a.x*a.x+c,t*a.x*a.y-s*a.z,t*a.x*a.z+s*a.y},
            {t*a.x*a.y+s*a.z,t*a.y*a.y+c,t*a.y*a.z-s*a.x},
            {t*a.x*a.z-s*a.y,t*a.y*a.z+s*a.x,t*a.z*a.z+c}};
    }

    static double[][] multiply(double[][] a,double[][] b) {
        double[][] r=new double[3][3];
        for(int i=0;i<3;i++)for(int j=0;j<3;j++)for(int k=0;k<3;k++)r[i][j]+=a[i][k]*b[k][j];
        return r;
    }

    private static Vec3 column(double[] s,int j) { return new Vec3(s[6+j],s[9+j],s[12+j]); }

    private static double[] derivative(double[] s,DiscParams d,double rho,Vec3 wind) {
        double[] out=new double[18];
        Vec3 vel=new Vec3(s[3],s[4],s[5]);
        Vec3 e1=column(s,0),e2=column(s,1),e3=column(s,2);
        Vec3 omegaB=new Vec3(s[15],s[16],s[17]);
        Vec3 vAir=vel.sub(wind);
        double speed=Math.max(vAir.length(),.5);
        Vec3 vhat=vAir.scale(1/speed);
        double vn=vAir.dot(e3);
        Vec3 inPlane=vAir.sub(e3.scale(vn));
        double vp=inPlane.length();
        Vec3 u=vp>1e-6?inPlane.scale(1/vp):e1;
        double alpha=-Math.atan2(vn,vp);

        double q=.5*rho*speed*speed,area=d.area(),qA=q*area;
        double aEff=.45*Math.tanh(alpha/.45);      // lift stalls instead of growing without limit
        double cl=d.cl0+d.clAlpha*aEff;
        double cd=d.cd0+d.cdAlpha*(alpha-d.alpha0)*(alpha-d.alpha0);
        Vec3 lift=e3.sub(vhat.scale(e3.dot(vhat))).normalized();
        Vec3 force=vhat.scale(-qA*cd).add(lift.scale(qA*cl));
        Vec3 accel=force.scale(1/d.massKg).add(new Vec3(0,0,-G));

        Vec3 pitchAxis=u.cross(e3);                // nose-up torque direction
        Vec3 omegaW=e1.scale(omegaB.x).add(e2.scale(omegaB.y)).add(e3.scale(omegaB.z));
        double nd=d.diameterM/(2*speed);
        double qAd=qA*d.diameterM;
        double pitchMoment=qAd*(d.cm0+d.cmAlpha*aEff+d.ratingMoment(speed)+d.pitchDamp*omegaW.dot(pitchAxis)*nd);
        double rollMoment=qAd*(d.crSpin*omegaB.z*nd+d.rollDamp*omegaW.dot(u)*nd);
        Vec3 torqueW=pitchAxis.scale(pitchMoment).add(u.scale(rollMoment));
        double tx=torqueW.dot(e1),ty=torqueW.dot(e2),tz=torqueW.dot(e3)+qAd*d.spinDecay*omegaB.z;

        double wx=omegaB.x,wy=omegaB.y,wz=omegaB.z;
        out[0]=vel.x;out[1]=vel.y;out[2]=vel.z;
        out[3]=accel.x;out[4]=accel.y;out[5]=accel.z;
        // R' = R [omega]x
        double[][] sk={{0,-wz,wy},{wz,0,-wx},{-wy,wx,0}};
        for(int i=0;i<3;i++)for(int j=0;j<3;j++) {
            double sum=0;
            for(int k=0;k<3;k++)sum+=s[6+i*3+k]*sk[k][j];
            out[6+i*3+j]=sum;
        }
        // Euler's equations with I = diag(ixy, ixy, izz)
        out[15]=(tx-(d.izz-d.ixy)*wy*wz)/d.ixy;
        out[16]=(ty-(d.ixy-d.izz)*wx*wz)/d.ixy;
        out[17]=tz/d.izz;
        return out;
    }

    private static void orthonormalize(double[] s) {
        Vec3 c0=column(s,0).normalized();
        Vec3 c2=c0.cross(column(s,1)).normalized();
        Vec3 c1=c2.cross(c0);
        double[][] c={{c0.x,c0.y,c0.z},{c1.x,c1.y,c1.z},{c2.x,c2.y,c2.z}};
        for(int j=0;j<3;j++)for(int i=0;i<3;i++)s[6+i*3+j]=c[j][i];
    }

    public static Result simulate(DiscParams disc,Throw th) {
        double rho=airDensity(th.elevationFt,th.temperatureF);
        DiscParams d=disc.atLaunch(th.mph*.44704,rho);
        double ws=th.windMph*.44704,wa=Math.toRadians(th.windFromDeg);
        // wind blows toward the thrower for a headwind: air moves in -x
        Vec3 wind=new Vec3(-ws*Math.cos(wa),-ws*Math.sin(wa),0);
        double[] s=initial(d,th,rho);
        Result res=new Result();
        double t=0,apex=s[2];
        res.samples.add(sample(s,0,wind));
        double[] prev=s.clone();
        while(t<20) {
            double[] k1=derivative(s,d,rho,wind);
            double[] k2=derivative(add(s,k1,DT/2),d,rho,wind);
            double[] k3=derivative(add(s,k2,DT/2),d,rho,wind);
            double[] k4=derivative(add(s,k3,DT),d,rho,wind);
            prev=s;
            double[] n=new double[18];
            for(int i=0;i<18;i++)n[i]=s[i]+DT/6*(k1[i]+2*k2[i]+2*k3[i]+k4[i]);
            orthonormalize(n);
            t+=DT;
            if(n[2]<=0) {
                double f=prev[2]/(prev[2]-n[2]);
                double[] hit=new double[18];
                for(int i=0;i<18;i++)hit[i]=prev[i]+f*(n[i]-prev[i]);
                orthonormalize(hit);
                hit[2]=0;
                res.samples.add(sample(hit,t-DT+f*DT,wind));
                break;
            }
            s=n;
            apex=Math.max(apex,s[2]);
            res.samples.add(sample(s,t,wind));
        }
        Sample end=res.last();
        double mirror=th.leftHanded?-1:1;
        res.carryFeet=end.position.x/.3048;
        res.lateralFeet=-end.position.y/.3048*mirror;
        for(Sample sm:res.samples) {
            double right=-sm.position.y/.3048;
            if(right>res.turnFeet){res.turnFeet=right;res.turnAtFeet=sm.position.x/.3048;}
        }
        res.hangTimeS=end.t;
        res.apexFeet=apex/.3048;
        res.landingSpeedMph=end.speed/.44704;
        if(th.leftHanded) {
            ArrayList<Sample> m=new ArrayList<>();
            for(Sample sm:res.samples)m.add(new Sample(sm.t,mirrorY(sm.position),mirrorY(sm.normal),mirrorY(sm.forward),sm.speed,sm.spinRps,sm.alphaDeg));
            res.samples.clear();res.samples.addAll(m);
        }
        return res;
    }

    private static Vec3 mirrorY(Vec3 v) { return new Vec3(v.x,-v.y,v.z); }

    private static double[] add(double[] s,double[] k,double h) {
        double[] r=new double[18];
        for(int i=0;i<18;i++)r[i]=s[i]+h*k[i];
        return r;
    }

    private static Sample sample(double[] s,double t,Vec3 wind) {
        Vec3 vel=new Vec3(s[3],s[4],s[5]);
        Vec3 e3=column(s,2);
        Vec3 vAir=vel.sub(wind);
        double vn=vAir.dot(e3),vp=vAir.sub(e3.scale(vn)).length();
        return new Sample(t,new Vec3(s[0],s[1],s[2]),e3,column(s,0),vel.length(),Math.abs(s[17])/(2*Math.PI),
            Math.toDegrees(-Math.atan2(vn,vp)));
    }
}
