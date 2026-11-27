package ua.kpi.hrabenko.b3;
import java.util.*;

public record RunResult(int threshold, long seed, double durationMs, double meanQueue, int maxQueue,
                        double reserveShare, double meanWaitMs, int measuredPackets,
                        int generated, int rejectedAtA, int rejectedAtB, int delivered1, int delivered2,
                        int reserveActivations, long inSystemStart, long inSystemEnd,
                        double[] queueProbabilities, long invariantChecks) {

    public RunResult { queueProbabilities = queueProbabilities.clone(); }
    @Override public double[] queueProbabilities() { return queueProbabilities.clone(); }
    public Map<String,Double> metrics() {
        Map<String,Double> m = new LinkedHashMap<>();
        m.put("mean_queue", meanQueue); m.put("max_queue", (double)maxQueue);
        m.put("mean_wait_ms", meanWaitMs); m.put("reserve_percent", 100*reserveShare);
        m.put("generated", (double)generated); m.put("rejected_A", (double)rejectedAtA);
        m.put("rejected_B", (double)rejectedAtB); m.put("delivered_BC1", (double)delivered1);
        m.put("delivered_BC2", (double)delivered2); m.put("delivered_total", (double)(delivered1+delivered2));
        m.put("reserve_activations", (double)reserveActivations);
        m.put("measured_waits", (double)measuredPackets); m.put("in_system_start", (double)inSystemStart);
        m.put("in_system_end", (double)inSystemEnd);
        return Collections.unmodifiableMap(m);
    }
}
