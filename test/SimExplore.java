import com.buddyapps.discflight.FlightModel;
import com.buddyapps.discsim.*;

/** Prints simulator output beside the app's current estimates. */
public class SimExplore {
    public static void main(String[] a) {
        double[][] discs={{13,5,-1,3},{12,5,-1,3},{12,6,-3,2},{9,5,-2,2},{9,4,0,4},{7,5,-1,1},{5,5,0,1},{5,4,0,2.5},{2,3,0,2}};
        DiscParams.Tuning t=new DiscParams.Tuning();
        double air=FlightModel.airDensityFactor(750);
        for(double mph:new double[]{38,47,60}) {
            System.out.println("== "+mph+" mph   (sim vs app model)");
            for(double[] f:discs) {
                DiscParams p=DiscParams.fromFlightNumbers(f[0],f[1],f[2],f[3],175,t);
                FlightSim.Throw th=new FlightSim.Throw();th.mph=mph;
                FlightSim.Result r=FlightSim.simulate(p,th);
                FlightModel.Spec spec=new FlightModel.Spec(175,f[0],f[1],f[2],f[3],0);
                System.out.printf("%4.0f/%.0f/%.0f/%.1f  sim %4.0f ft %+4.0f lat  hang %.1fs apex %3.0f ft | app %4d ft %+4d lat%n",f[0],f[1],f[2],f[3],
                    r.carryFeet,r.lateralFeet,r.hangTimeS,r.apexFeet,FlightModel.estimateFeet(spec,(int)mph,air),FlightModel.estimateLateralFeet(spec,(int)mph));
            }
        }
    }
}
