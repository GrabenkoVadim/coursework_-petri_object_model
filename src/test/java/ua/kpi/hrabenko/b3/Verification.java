package ua.kpi.hrabenko.b3;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import ua.kpi.hrabenko.b3.model.*;
import ua.kpi.hrabenko.b3.petri.*;
import ua.kpi.hrabenko.b3.statistics.QueueStatistics;

public final class Verification {
    interface Check { String run() throws Exception; }
    private static PrintWriter report;
    private static int passed, failed;
    private record B(NodeB node, Place out1, Place out2, SimulationEngine engine) {}
    private static Place p(String s,int n){return new Place(s,n);}
    private static B b(int n1,int n2) {
        Place out1=p("out1",0),out2=p("out2",0);
        NodeB b=new NodeB(p("in1",n1),p("in2",n2),out1,out2,20);
        return new B(b,out1,out2,new SimulationEngine(List.of(b.object()),42));
    }
    private static void require(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception {
        Files.createDirectories(Path.of("results"));
        try(PrintWriter out=new PrintWriter(Files.newBufferedWriter(Path.of("results/verification.csv"),StandardCharsets.UTF_8))) {
            report=out;out.println("test,input,time_ms,expected,actual,status");
            test("A capacity","input=21;capacity=20",1,"queue=18;rejected=1;inFlight=2",()->{
                Place in=p("in",21);NodeA a=new NodeA(in,p("b1",0),p("b2",0));
                new SimulationEngine(List.of(a.object()),42).runUntil(1);
                require(a.queuedPackets()==18&&a.rejectedPackets()==1&&in.marking()==0&&a.object().pendingCount()==2,"A capacity");return "queue=18;rejected=1;inFlight=2";
            });
            test("BC2 route","B1=0;B2=1;H=20",26,"out1=0;out2=1;queue=0;reserve=false",()->{
                B b=b(0,1);b.engine.runUntil(26);require(b.out1.marking()==0&&b.out2.marking()==1&&b.node.queuedPackets()==0&&!b.node.isReserveOn(),"BC2");return "out1=0;out2=1;queue=0;reserve=false";
            });
            test("BC1 route","B1=1;B2=0;H=20",30,"out1=1;out2=0;queue=0;reserve=false",()->{
                B b=b(1,0);b.engine.runUntil(30);require(b.out1.marking()==1&&b.out2.marking()==0&&b.node.queuedPackets()==0&&!b.node.isReserveOn(),"BC1");return "out1=1;out2=0;queue=0;reserve=false";
            });
            test("Reserve threshold","B2=20;H=20",1,"queue=19;activations=1;reserve=false",()->{
                B b=b(0,20);b.engine.runUntil(1);require(b.node.queuedPackets()==19&&b.node.reserveActivations()==1&&!b.node.isReserveOn(),"threshold");return "queue=19;activations=1;reserve=false";
            });
            test("B overflow","B2=26;capacity=25;H=20",1,"queue=24;rejected=1;reserve=true",()->{
                B b=b(0,26);b.engine.runUntil(1);require(b.node.queuedPackets()==24&&b.node.rejectedPackets()==1&&b.node.isReserveOn(),"overflow");return "queue=24;rejected=1;reserve=true";
            });
            test("Fast delay and horizon","B2=20;fast=15",15.001,"output at 14.999/15/15.001 = 0/0/1",()->{
                B b=b(0,20);b.engine.runUntil(14.999);require(b.out2.marking()==0,"before15");b.engine.runUntil(15);require(b.out2.marking()==0,"exclusive15");b.engine.runUntil(15.001);require(b.out2.marking()==1,"after15");return "output at 14.999/15/15.001 = 0/0/1";
            });
            test("Continuation and RNG","H=20;seed=42;split=1234.567",20000,"identical full net states at all checkpoints",()->{
                SimulationModel a=new SimulationModel(Configuration.baseline(20),42,0),b=new SimulationModel(Configuration.baseline(20),42,0);
                b.engine.runUntil(1234.567);
                for(int t=2000;t<=20000;t+=2000){a.engine.runUntil(t);b.engine.runUntil(t);require(state(a).equals(state(b)),"split at "+t);}
                return "identical full net states at all checkpoints";
            });
            test("Time-weighted statistics","Q=2 for 2ms;Q=4 for 2ms;reserve on 2ms",4,"mean=3;max=4;reserve=0.5;P2=P4=0.5",()->{
                QueueStatistics s=new QueueStatistics(25);s.record(2,2,false);s.record(2,4,true);
                require(s.meanQueue()==3&&s.maxQueue()==4&&s.reserveProbability()==.5&&s.probabilityOfQueueLength(2)==.5&&s.probabilityOfQueueLength(4)==.5,"statistics");return "mean=3;max=4;reserve=0.5;P2=P4=0.5";
            });
            test("Weighted and read arcs","input=2;read=3;weights=2/3;delay=5",5.001,"input=0;read=3;output before/after=0/2",()->{
                Place in=p("tokens",2),read=p("permission",3),dest=p("out",0);
                Transition t=new Transition("test",1,new Delay(5,0),List.of(new Arc(in,2)),List.of(new Arc(read,3)),List.of(new Arc(dest,2)));
                SimulationEngine e=new SimulationEngine(List.of(new PetriObject("test",List.of(t))),42);
                e.runUntil(1);require(in.marking()==0&&read.marking()==3&&dest.marking()==0,"read/input");e.runUntil(5.001);require(dest.marking()==2&&read.marking()==3,"output");return "input=0;read=3;output before/after=0/2";
            });
            test("Locality of priorities","two objects;shared token;priority 1 and 999;both orders",1,"first object wins in each order",()->{
                int wins=0;
                for(int seed=0;seed<100;seed++){
                    Place token=p("shared",1),lo=p("lo",0),hi=p("hi",0);
                    Transition low=new Transition("low",1,new Delay(0,0),List.of(new Arc(token,1)),List.of(),List.of(new Arc(lo,1)));
                    Transition high=new Transition("high",999,new Delay(0,0),List.of(new Arc(token,1)),List.of(),List.of(new Arc(hi,1)));
                    PetriObject a = new PetriObject("A", List.of(low));
                    PetriObject b = new PetriObject("B", List.of(high));
                    new SimulationEngine(seed % 2 == 0 ? List.of(a,b) : List.of(b,a),seed).runUntil(1);
                    require(lo.marking()+hi.marking()==1,"shared identity");wins+=lo.marking();
                    require(lo.marking() == (seed % 2 == 0 ? 1 : 0), "object order");
                }
                return "first object wins in each order;low wins="+wins;
            });
            test("Baseline balances and probabilities","H=20;warmup=10000;observation=100000;seed=42",110000,"all invariants;sum(P)=1;B losses=0",()->{
                RunResult r=Main.run(Configuration.baseline(20),10000,100000,42);
                require(Math.abs(Arrays.stream(r.queueProbabilities()).sum()-1)<1e-10&&r.rejectedAtB()==0,"baseline");return "all invariants;sum(P)=1;B losses=0;checks="+r.invariantChecks();
            });
            test("No reserve","H=26;seed=42",30000,"reserve=0;B losses positive;balances hold",()->{
                RunResult r=Main.run(Configuration.baseline(26),0,30000,42);require(r.reserveShare()==0&&r.reserveActivations()==0&&r.rejectedAtB()>0,"no reserve");return "reserve=0;B losses="+r.rejectedAtB()+";balances hold";
            });
            test("Low load","interarrival=100 deterministic;seed=42",10000,"queue=0;wait=0;reserve=0;no losses",()->{
                Configuration c=Configuration.baseline(20);
                RunResult r=Main.run(new Configuration(20,25,20,new Delay(100,0),c.ab1(),c.ab2(),c.bc1(),c.bc2(),c.fast()),0,10000,42);
                require(r.meanQueue()==0&&r.meanWaitMs()==0&&r.reserveShare()==0&&r.rejectedAtA()==0&&r.rejectedAtB()==0,"low load");return "queue=0;wait=0;reserve=0;no losses";
            });
            test("Empty isolated net","B1=B2=0;H=20",100,"no events;no queue;no losses;reserve off",()->{
                B b=b(0,0);b.engine.runUntil(100);require(b.node.queuedPackets()==0&&b.node.rejectedPackets()==0&&!b.node.isReserveOn()&&b.node.object().pendingCount()==0,"empty");return "no events;no queue;no losses;reserve off";
            });
        }
        trace();System.out.println("Passed="+passed+" Failed="+failed);if(failed>0)throw new AssertionError("ua.kpi.hrabenko.b3.Verification failed");
    }
    private static void test(String name,String input,double time,String expected,Check c){
        try{String actual=c.run();passed++;line(name,input,time,expected,actual,"PASS");}catch(Exception|AssertionError e){failed++;line(name,input,time,expected,e.toString(),"FAIL");}
    }
    private static void line(String n,String in,double t,String expected,String actual,String status){
        report.println(String.join(",",q(n),q(in),Double.toString(t),q(expected),q(actual),status));report.flush();System.out.println(status+" "+n+" | "+actual);
    }
    private static String q(String s){return "\""+s.replace("\"","\"\"")+"\"";}
    private static String state(SimulationModel m){
        StringBuilder s=new StringBuilder();for(PetriObject o:m.objects){s.append(o.name()).append(':').append(o.nextEventTime());for(Place p:o.places())s.append('|').append(p.name()).append('=').append(p.marking());for(Transition t:o.transitions())s.append('@').append(t.name()).append('=').append(o.pendingCount(t));}
        return s.append("wait=").append(m.waiting.meanWaitMs()).append("/n=").append(m.waiting.measuredPackets()).toString();
    }
    private static void trace()throws IOException{
        try(PrintWriter out=new PrintWriter(Files.newBufferedWriter(Path.of("results/event-trace.txt"),StandardCharsets.UTF_8))){
            out.println("Isolated node B; BC2 input=20; H=20; seed=42; horizon=15.001 exclusive");
            NodeB b=new NodeB(p("in1",0),p("in2",20),p("out1",0),p("out2",0),20);
            SimulationEngine e=new SimulationEngine(List.of(b.object()),42,(t,time)->{if(!t.name().startsWith("Admit"))out.printf(Locale.ROOT,"t=%.3f START %s%n",time,t.name());},(t,time)->{if(!t.name().startsWith("Admit"))out.printf(Locale.ROOT,"t=%.3f COMPLETE %s%n",time,t.name());});
            e.runUntil(15.001);
        }
    }
}
