import com.buddyapps.discsim.*;
import java.util.*;
import java.nio.file.*;
public class Refine { public static void main(String[] a) throws Exception {
 List<SimCalibration.Target> all=Calibrate.targets(),t=new ArrayList<>();
 for(SimCalibration.Target g:all)if(g.mph==47||g.mph==56)t.add(g);
 Map<String,Double> m=new HashMap<>();
 for(String l:Files.readAllLines(Paths.get(a[0])))if(l.contains("="))m.put(l.split("=")[0],Double.parseDouble(l.split("=")[1]));
 double[] v=new double[SimCalibration.NAMES.length];
 for(int i=0;i<v.length;i++)v[i]=m.get(SimCalibration.NAMES[i]);
 SimCalibration.FREE=new boolean[v.length];for(int i=0;i<v.length;i++)SimCalibration.FREE[i]=true;
 double[] best=SimCalibration.fit(v,t,750,Integer.parseInt(a[1]),Long.parseLong(a[2]));
 System.out.println("best "+SimCalibration.error(SimCalibration.fromVector(best),t,750));
 for(int i=0;i<best.length;i++)System.out.printf("%s=%.5f%n",SimCalibration.NAMES[i],best[i]);
}}
