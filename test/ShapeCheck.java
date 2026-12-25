import com.buddyapps.discflight.FlightModel;
import com.buddyapps.discsim.*;
import java.util.*;
public class ShapeCheck { public static void main(String[] a){
 for(SimCalibration.Target g:Calibrate.targets()){
  if(g.mph!=47&&g.mph!=65)continue;
  DiscParams p=DiscParams.fromFlightNumbers(g.speed,g.glide,g.turn,g.fade,175,new DiscParams.Tuning());
  FlightSim.Throw th=new FlightSim.Throw();th.mph=g.mph;
  FlightSim.Result r=FlightSim.simulate(p,th);
  StringBuilder sb=new StringBuilder(String.format("%.0f/%.0f/%.0f/%.0f@%.0f carry %.0f/%.0f  lat",g.speed,g.glide,g.turn,g.fade,g.mph,r.carryFeet,g.carryFeet));
  for(int k=0;k<3;k++)sb.append(String.format(" %+.0f/%+.0f",SimCalibration.lateralAt(r,SimCalibration.SHAPE_AT[k]),g.shape[k]));
  sb.append(String.format(" end %+.0f/%+.0f",r.lateralFeet,g.finalLateral));
  System.out.println(sb);}}}
