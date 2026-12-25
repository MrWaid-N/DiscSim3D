import com.buddyapps.discsim.*;
import java.util.*;
public class Search { public static void main(String[] a){
 List<SimCalibration.Target> all=Calibrate.targets(),t=new ArrayList<>();
 for(SimCalibration.Target g:all)if(g.mph==47||g.mph==56)t.add(g);
 double[] base=SimCalibration.toVector(new DiscParams.Tuning());
 Random rng=new Random(Long.parseLong(a[1]));
 double be=1e18;double[] best=null;
 int n=Integer.parseInt(a[0]);
 for(int i=0;i<n;i++){
  double[] c=base.clone();
  c[5]=Math.exp(Math.log(.0003)+rng.nextDouble()*Math.log(.02/.0003));
  c[6]=.5+rng.nextDouble()*8;
  c[7]=rng.nextDouble()*.05;
  c[8]=Math.exp(Math.log(.0003)+rng.nextDouble()*Math.log(.02/.0003));
  c[9]=base[9]*Math.exp((rng.nextDouble()*2-1)*1.0);
  c[10]=2+rng.nextDouble()*4;
  c[11]=.5+rng.nextDouble()*5;
  c[12]=.6+rng.nextDouble()*.4;
  c[13]=rng.nextDouble()*4;
  c[14]=-Math.exp(Math.log(.0005)+rng.nextDouble()*Math.log(.15/.0005));
  c[15]=0;
  double e=SimCalibration.error(SimCalibration.fromVector(c),t,750);
  if(e<be){be=e;best=c;System.out.printf("%d err %.2f%n",i,e);}
 }
 System.out.println("best "+be);
 for(int i=0;i<best.length;i++)System.out.printf("%s=%.5f%n",SimCalibration.NAMES[i],best[i]);
}}
