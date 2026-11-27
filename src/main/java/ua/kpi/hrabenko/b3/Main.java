package ua.kpi.hrabenko.b3;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import ua.kpi.hrabenko.b3.model.*;
import ua.kpi.hrabenko.b3.statistics.QueueStatistics;

public final class Main {
    public static final int RUN_COUNT = 30;
    public static final double T_CRITICAL = 2.04523;
    public static final double WARMUP_MS = 10_000, DURATION_MS = 100_000;
    public record Interval(double mean, double sd, double halfWidth) {}

    public static void main(String[] args) throws Exception {

        boolean controlOnly = args.length > 0 && args[0].equals("--control-refinement");
        Path directory = Path.of(controlOnly ? "results/control-refinement" : "results"); Files.createDirectories(directory);

        long[] seeds = seeds();

        if (!controlOnly) writePlan(directory);
        try (PrintWriter log = writer(directory.resolve("experiment-log.txt"));
             PrintWriter raw = writer(directory.resolve("runs.csv"));
             PrintWriter summary = writer(directory.resolve("summary.csv"));
             PrintWriter distribution = writer(directory.resolve("queue-distribution.csv"));
             PrintWriter precision = writer(directory.resolve("precision.csv"))) {
            log.println("Algorithm: local Petri-object calendars and local priorities; horizon is exclusive.");
            log.printf(Locale.ROOT,"warmup_ms=%.0f duration_ms=%.0f runs=%d%n",WARMUP_MS,DURATION_MS,RUN_COUNT);
            raw.println("threshold,run,seed,metric,value");
            summary.println("threshold,metric,n,mean,sd,half_width,ci_low,ci_high");
            distribution.println("threshold,queue_length,n,mean_probability,half_width,ci_low,ci_high");
            precision.println("threshold,metric,half_width,tolerance,pass");
            for (int threshold=controlOnly ? 26 : 20;threshold<=26;threshold++) {
                List<RunResult> results = new ArrayList<>();
                for (int i=0;i<seeds.length;i++) {
                    RunResult run = run(Configuration.baseline(threshold),WARMUP_MS,threshold == 26 ? 5_000_000 : DURATION_MS,seeds[i]);
                    results.add(run);
                    for(var e:run.metrics().entrySet()) raw.printf(Locale.ROOT,"%d,%d,%d,%s,%.12f%n",threshold,i+1,seeds[i],e.getKey(),e.getValue());
                }
                log.println("\nThreshold="+threshold+" observation_ms="+results.get(0).durationMs());
                for(String metric:results.get(0).metrics().keySet()) {
                    Interval v = interval(results.stream().mapToDouble(x->x.metrics().get(metric)).toArray());
                    summary.printf(Locale.ROOT,"%d,%s,%d,%.12f,%.12f,%.12f,%.12f,%.12f%n",threshold,metric,RUN_COUNT,v.mean,v.sd,v.halfWidth,v.mean-v.halfWidth,v.mean+v.halfWidth);
                    log.printf(Locale.ROOT,"%s=%.6f CI=[%.6f,%.6f]%n",metric,v.mean,v.mean-v.halfWidth,v.mean+v.halfWidth);
                    double tolerance = switch(metric) {case "mean_queue" -> .1;case "mean_wait_ms" -> 1;case "reserve_percent" -> 1;default -> Double.NaN;};
                    if(Double.isFinite(tolerance)) precision.printf(Locale.ROOT,"%d,%s,%.12f,%.4f,%b%n",threshold,metric,v.halfWidth,tolerance,v.halfWidth<=tolerance);
                }
                for(int q=0;q<=25;q++) {
                    final int k=q;
                    Interval v=interval(results.stream().mapToDouble(x->x.queueProbabilities()[k]).toArray());
                    distribution.printf(Locale.ROOT,"%d,%d,%d,%.12f,%.12f,%.12f,%.12f%n",threshold,q,RUN_COUNT,v.mean,v.halfWidth,v.mean-v.halfWidth,v.mean+v.halfWidth);
                }
                log.println("largest_observed_queue="+results.stream().mapToInt(RunResult::maxQueue).max().orElseThrow());
                log.println("runs_with_B_losses="+results.stream().filter(x->x.rejectedAtB()>0).count());
                log.println("invariant_checks="+results.stream().mapToLong(RunResult::invariantChecks).sum());
                log.flush(); raw.flush(); summary.flush(); distribution.flush(); precision.flush();
                System.out.println("Completed threshold "+threshold);
            }
        }
        if (controlOnly) return;
        checkWarmup(directory,seeds);
        trajectory(directory,20,42);
        trajectory(directory,26,42);
        System.out.println("Completed experiments: results/");
    }
    public static long[] seeds() {
        long[] s=new long[RUN_COUNT]; var random=new SplittableRandom(42);
        for(int i=0;i<s.length;i++)s[i]=random.nextLong(); return s;
    }
    public static RunResult run(Configuration c,double warmup,double duration,long seed) {
        if(!Double.isFinite(warmup)||!Double.isFinite(duration)||warmup<0||duration<=0)
            throw new IllegalArgumentException("Invalid observation interval");
        SimulationModel m=new SimulationModel(c,seed,warmup);
        m.engine.runUntil(warmup);
        int g=m.generated.marking(), a=m.nodeA.rejectedPackets(), b=m.nodeB.rejectedPackets();
        int d1=m.nodeC.deliveredThroughBC1(), d2=m.nodeC.deliveredThroughBC2(), activations=m.nodeB.reserveActivations();
        long inStart=m.inSystem();
        QueueStatistics stats=new QueueStatistics(c.capacityB());
        m.engine.runUntil(warmup+duration,dt->stats.record(dt,m.nodeB.queuedPackets(),m.nodeB.isReserveOn()));
        m.verify();
        double[] p=new double[c.capacityB()+1];
        for(int q=0;q<p.length;q++)p[q]=stats.probabilityOfQueueLength(q);
        RunResult result=new RunResult(c.threshold(),seed,duration,stats.meanQueue(),stats.maxQueue(),stats.reserveProbability(),m.waiting.meanWaitMs(),m.waiting.measuredPackets(),
                m.generated.marking()-g,m.nodeA.rejectedPackets()-a,m.nodeB.rejectedPackets()-b,
                m.nodeC.deliveredThroughBC1()-d1,m.nodeC.deliveredThroughBC2()-d2,m.nodeB.reserveActivations()-activations,
                inStart,m.inSystem(),p,m.invariantChecks());
        if(result.generated()+inStart != result.rejectedAtA()+result.rejectedAtB()+result.delivered1()+result.delivered2()+result.inSystemEnd())
            throw new IllegalStateException("Observation packet balance");
        return result;
    }
    public static Interval interval(double[] x) {
        if(x.length!=RUN_COUNT)throw new IllegalArgumentException("t critical value is configured for 30 runs");
        double mean=Arrays.stream(x).average().orElseThrow(), ss=0;
        for(double v:x)ss+=(v-mean)*(v-mean);
        double sd=Math.sqrt(ss/(x.length-1));return new Interval(mean,sd,T_CRITICAL*sd/Math.sqrt(x.length));
    }
    private static void checkWarmup(Path directory,long[] seeds) throws IOException {
        try(PrintWriter csv=writer(directory.resolve("warmup.csv"))) {
            csv.println("threshold,start_ms,end_ms,metric,n,mean_difference,half_width,ci_low,ci_high,tolerance,equivalent_within_tolerance");
            for(int h=20;h<=26;h++) {
                RunResult[] reference=new RunResult[RUN_COUNT];
                for(int i=0;i<RUN_COUNT;i++)reference[i]=run(Configuration.baseline(h),30000,5000,seeds[i]);
                int[] starts=h==20?new int[]{0,2000,5000,10000,15000,20000}:new int[]{10000};
                for(int start:starts) {
                    double[] dq=new double[RUN_COUNT], dr=new double[RUN_COUNT];
                    for(int i=0;i<RUN_COUNT;i++) {
                        RunResult current=run(Configuration.baseline(h),start,5000,seeds[i]);
                        dq[i]=current.meanQueue()-reference[i].meanQueue();
                        dr[i]=100*(current.reserveShare()-reference[i].reserveShare());
                    }
                    writeWarmup(csv,h,start,"mean_queue",dq,.15);
                    writeWarmup(csv,h,start,"reserve_percent",dr,2);
                }
                csv.flush();System.out.println("Warmup check threshold "+h);
            }
        }
    }
    private static void writeWarmup(PrintWriter csv,int h,int start,String metric,double[] differences,double tolerance) {
        Interval v=interval(differences);
        csv.printf(Locale.ROOT,"%d,%d,%d,%s,%d,%.12f,%.12f,%.12f,%.12f,%.4f,%b%n",h,start,start+5000,metric,RUN_COUNT,v.mean,v.halfWidth,v.mean-v.halfWidth,v.mean+v.halfWidth,tolerance,Math.abs(v.mean)+v.halfWidth<=tolerance);
    }
    private static void trajectory(Path directory,int threshold,long seed)throws IOException {
        SimulationModel m=new SimulationModel(Configuration.baseline(threshold),seed,WARMUP_MS);
        try(PrintWriter csv=writer(directory.resolve("trajectory-H"+threshold+".csv"))) {
            csv.println("time_ms,queue_A,queue_B,reserve_on,generated,delivered,rejected_A,rejected_B");
            for(int t=1000;t<=WARMUP_MS+DURATION_MS;t+=1000) {
                m.engine.runUntil(t);
                csv.printf(Locale.ROOT,"%d,%d,%d,%b,%d,%d,%d,%d%n",t,m.nodeA.queuedPackets(),m.nodeB.queuedPackets(),m.nodeB.isReserveOn(),m.generated.marking(),m.nodeC.deliveredPackets(),m.nodeA.rejectedPackets(),m.nodeB.rejectedPackets());
            }
        }
    }
    private static void writePlan(Path directory)throws IOException {
        try(PrintWriter csv=writer(directory.resolve("plan.csv"))) {
            csv.println("threshold,capacity_A,capacity_B,arrival_min_ms,arrival_max_ms,AB1_ms,AB2_min_ms,AB2_max_ms,BC1_min_ms,BC1_max_ms,BC2_ms,fast_ms,warmup_ms,observation_ms,runs");
            for(int h=20;h<=26;h++) csv.println(h+",20,25,5,15,20,15,25,22,28,25,15,10000,"+(h==26?5000000:100000)+",30");
        }
    }
    private static PrintWriter writer(Path path)throws IOException {
        return new PrintWriter(Files.newBufferedWriter(path,StandardCharsets.UTF_8));
    }
}
