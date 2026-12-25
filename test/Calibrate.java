import com.buddyapps.discflight.FlightModel;
import com.buddyapps.discsim.*;
import java.util.*;

/** Fits the simulator to the app's existing flight model. Run: test/calibrate.sh */
public class Calibrate {
    public static final double[][] DISCS={
        {13,5,-1,3},{12,5,-1,3},{12,6,-3,2},{11,5,-1,3},{10,5,-3,1},{9,5,-2,2},{9,4,0,4},{7,5,-1,1},
        {7,5,0,3},{6,5,-2,1},{5,5,0,1},{5,4,0,2.5},{4,3,0,4},{2,3,0,2}};
    public static List<SimCalibration.Target> targets() {
        double air=FlightModel.airDensityFactor(750);
        List<SimCalibration.Target> out=new ArrayList<>();
        for(double[] d:DISCS)for(double mph:new double[]{38,47,56,65}) {
            FlightModel.Spec spec=new FlightModel.Spec(175,d[0],d[1],d[2],d[3],0);
            SimCalibration.Target tg=new SimCalibration.Target(d[0],d[1],d[2],d[3],175,mph,
                FlightModel.estimateFeet(spec,(int)mph,air),FlightModel.estimateLateralFeet(spec,(int)mph));
            // Visible shape: the turn is shown about 2x as strong as the app draws it, then fades back late.
            double power=FlightModel.armSpeedRatio(spec,(int)mph);
            double turn=-spec.effectiveTurn()*Math.pow(power,1.2)*8.5*1.6;
            double fade=-spec.effectiveFade()*FlightModel.fadeFactor(power)*11;
            tg.shape=new double[SimCalibration.SHAPE_AT.length];
            for(int k=0;k<tg.shape.length;k++) {
                float t=(float)SimCalibration.SHAPE_AT[k];
                tg.shape[k]=turn*FlightModel.smoothRamp(t,.12f,.62f,1f)+fade*FlightModel.smoothRamp(t,.45f,1f,2.2f);
            }
            tg.finalLateral=turn+fade;
            out.add(tg);
        }
        return out;
    }
    public static void main(String[] a) {
        List<SimCalibration.Target> t=targets();
        SimCalibration.FREE=new boolean[]{false,false,false,false,false,true,true,true,true,true,true};
        double[] v=SimCalibration.toVector(new DiscParams.Tuning());
        System.out.println("start error "+SimCalibration.error(SimCalibration.fromVector(v),t,750));
        double[] best=SimCalibration.fit(v,t,750,a.length>0?Integer.parseInt(a[0]):60,1);
        System.out.println("final error "+SimCalibration.error(SimCalibration.fromVector(best),t,750));
        for(int i=0;i<best.length;i++)System.out.printf("%s=%.5f%n",SimCalibration.NAMES[i],best[i]);
    }
}
