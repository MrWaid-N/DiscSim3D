import com.buddyapps.discsim.*;
public class Trace {
    public static void main(String[] a) {
        DiscParams p=DiscParams.fromFlightNumbers(12,5,-1,3,175,new DiscParams.Tuning());
        FlightSim.Throw th=new FlightSim.Throw();th.mph=60;
        FlightSim.Result r=FlightSim.simulate(p,th);
        for(int i=0;i<r.samples.size();i+=25){FlightSim.Sample s=r.samples.get(i);
            System.out.printf("t%.2f x%.1f y%.1f z%.2f v%.1f alpha%.1f spin%.1f n=(%.2f,%.2f,%.2f)%n",s.t,s.position.x,s.position.y,s.position.z,s.speed,s.alphaDeg,s.spinRps,s.normal.x,s.normal.y,s.normal.z);}
    }
}
