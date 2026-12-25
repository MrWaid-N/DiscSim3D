package com.buddyapps.discsim;

/**
 * Aerodynamic and mass properties of one disc. Coefficients follow the Hummel (2003) /
 * Potts & Crowther disc model: lift, drag, pitching and rolling moments as functions of angle of attack.
 * fromFlightNumbers() derives them from the published speed/glide/turn/fade ratings; the shape of that
 * mapping is a calibrated approximation (see SimCalibration), not measured wind-tunnel data.
 */
public final class DiscParams implements Cloneable {
    public double massKg=.175,diameterM=.211;
    public double izz,ixy;                 // moments of inertia (kg m^2)
    public double cl0,clAlpha;              // lift: CL = cl0 + clAlpha * alpha
    public double cd0,cdAlpha,alpha0;       // drag: CD = cd0 + cdAlpha * (alpha - alpha0)^2
    public double ratedSpeedMs,powerExp;
    /**
     * Turn and fade as pitching-moment contributions (nose-down early = turn, nose-up late = fade):
     * CM = cm0 + cmAlpha*alpha + fadeMoment*wFade(v/v0) - turnMoment*(v/v0)^turnExp*(v0/rated)^powerExp.
     */
    public double turnMoment,fadeMoment,turnExp,fadeExp,fadeStart;
    public double launchSpeedMs,powerScale=1;
    public double cm0,cmAlpha;              // pitching moment: CM = cm0 + cmAlpha * alpha
    public double crSpin,rollDamp,pitchDamp;// roll from spin, damping coefficients
    public double spinDecay;                // N m per (rad/s) scale (Hummel CN)

    /** Angle of attack (rad) at which lift just carries the weight at this speed and air density. */
    public double trimAlpha(double speedMs,double rho) {
        double cl=massKg*9.80665/(.5*rho*speedMs*speedMs*area());
        double a=(cl-cl0)/clAlpha;
        return Math.max(-.2,Math.min(.25,a));
    }

    /** Copy prepared for a throw: neutral angle of attack at the launch speed, and the power scaling of the turn. */
    public DiscParams atLaunch(double speedMs,double rho) {
        DiscParams c;
        try { c=(DiscParams)clone(); } catch(CloneNotSupportedException e) { throw new IllegalStateException(e); }
        c.launchSpeedMs=speedMs;
        c.powerScale=Math.pow(Math.max(.5,Math.min(1.5,speedMs/ratedSpeedMs)),powerExp);
        c.cm0=-cmAlpha*trimAlpha(speedMs,rho);
        return c;
    }

    /** Extra pitching moment coefficient from the turn and fade ratings at the current speed. */
    public double ratingMoment(double speedMs) {
        double x=Math.min(1.2,speedMs/launchSpeedMs);
        double early=Math.pow(Math.min(1,x),turnExp)*powerScale;
        double late=x>=fadeStart?0:Math.pow((fadeStart-x)/Math.max(.05,fadeStart-.5),fadeExp);
        return fadeMoment*late-turnMoment*early;
    }

    public double area() { return Math.PI*diameterM*diameterM/4; }

    /** Global tuning constants for the flight-number mapping; SimCalibration fits these. */
    public static final class Tuning {
        public double cdBase=0.02861,cdSpeedSlope=-0.01244;   // cd0 = base + slope*(speed-7)
        public double clBase=-0.00029,clGlideSlope=0.01091;      // cl0 = base + slope*glide
        public double clAlpha=5.63032;
        public double turnGain=0.01260,turnExp=12;     // nose-down moment per turn point, early in the flight
        public double fadeGain=0.00850,fadeExp=1.33093,fadeStart=0.84564;   // nose-up moment per fade point once speed falls below fadeStart*launch speed
        public double powerExp=0.72667;
        public double cmAlphaBase=0.08354;           // alpha stiffness
        public double turnSat=1.54276;                // very understable ratings saturate: -5 turn flies much like -3
        public double crSpin=0.00305,rollDamp=0,pitchDamp=0,spinDecay=-3.4e-5;
        public double cdAlpha=2.72,alpha0=-.07;
    }

    public static DiscParams fromFlightNumbers(double speed,double glide,double turn,double fade,double weightGrams,Tuning t) {
        DiscParams p=new DiscParams();
        p.massKg=weightGrams/1000.0;
        // Wider rims on faster discs are more slippery; diameter stays near the 21.1 cm PDGA-typical value.
        p.diameterM=.211;
        double r=p.diameterM/2;
        p.izz=p.massKg*r*r*.85;
        p.ixy=p.izz*.55;
        p.cd0=Math.max(.025,t.cdBase+t.cdSpeedSlope*(speed-7));
        p.cdAlpha=t.cdAlpha;
        p.alpha0=t.alpha0;
        p.cl0=t.clBase+t.clGlideSlope*glide;
        p.clAlpha=t.clAlpha;
        p.cmAlpha=Math.max(.004,t.cmAlphaBase);
        double effTurn=turn<0?-t.turnSat*Math.tanh(-turn/t.turnSat):turn;
        p.turnMoment=t.turnGain*(-effTurn);   // positive for understable discs; stable (positive turn) discs gain a little fade
        p.fadeMoment=t.fadeGain*fade;
        p.turnExp=t.turnExp;p.fadeExp=t.fadeExp;p.fadeStart=t.fadeStart;
        p.ratedSpeedMs=(speed*3+27)*.44704;
        p.powerExp=t.powerExp;
        p.crSpin=t.crSpin;p.rollDamp=t.rollDamp;p.pitchDamp=t.pitchDamp;p.spinDecay=t.spinDecay;
        return p;
    }
}
