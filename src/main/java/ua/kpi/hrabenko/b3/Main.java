package ua.kpi.hrabenko.b3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;

import ua.kpi.hrabenko.b3.model.NodeA;
import ua.kpi.hrabenko.b3.model.NodeB;
import ua.kpi.hrabenko.b3.model.NodeC;
import ua.kpi.hrabenko.b3.model.PacketGenerator;
import ua.kpi.hrabenko.b3.petri.Delay;
import ua.kpi.hrabenko.b3.petri.Place;
import ua.kpi.hrabenko.b3.petri.SimulationEngine;
import ua.kpi.hrabenko.b3.statistics.QueueStatistics;
import ua.kpi.hrabenko.b3.statistics.WaitingTimeStatistics;

public class Main {
    private static final int RUN_COUNT = 30;
    private static final int BUFFER_CAPACITY_B = 25;

    // Two-sided 95% Student's t critical value for 30 runs (29 degrees of freedom).
    private static final double T_CRITICAL = 2.04523;

    private record RunResult(
            double meanQueue,
            int maxQueue,
            double reserveShare,
            double meanWaitMs,
            int rejectedAtB,
            int reserveActivations
    ) {}

    public static void main(String[] args) {
        double warmupMs = 10_000;
        double durationMs = 100_000;

        long[] seeds = new long[RUN_COUNT];
        var random = new SplittableRandom(42);
        for (int i = 0; i < seeds.length; i++) {
            seeds[i] = random.nextLong();
        }

        System.out.println("Warm-up per run (ms) = " + warmupMs);
        System.out.println("Observation per run (ms) = " + durationMs);

        RunResult baseline = run(20, warmupMs, durationMs, 42);
        System.out.printf(Locale.ROOT,
                "Check seed 42: mean queue = %.4f, mean wait = %.4f ms, rejected B = %d%n",
                baseline.meanQueue(), baseline.meanWaitMs(), baseline.rejectedAtB());

        for (int threshold : new int[]{20, 21, 22, 23, 24, 25, 26}) {            List<RunResult> results = new ArrayList<>(RUN_COUNT);
            for (long seed : seeds) {
                results.add(run(threshold, warmupMs, durationMs, seed));
            }
            printSummary(threshold, results);
        }
        checkWarmup(seeds);
    }

    private static RunResult run(
            int threshold, double warmupMs, double durationMs, long seed
    ) {
        Place generated = new Place("Generated packets", 0);
        Place arrivalA = new Place("Arrival A", 0);
        Place arrivalB1 = new Place("Arrival B from AB1", 0);
        Place arrivalB2 = new Place("Arrival B from AB2", 0);
        Place arrivalC1 = new Place("Arrival C from BC1", 0);
        Place arrivalC2 = new Place("Arrival C from BC2", 0);

        var generator = PacketGenerator.create(arrivalA, generated, new Delay(10, 5));
        var nodeA = new NodeA(arrivalA, arrivalB1, arrivalB2);
        var nodeB = new NodeB(arrivalB1, arrivalB2, arrivalC1, arrivalC2, threshold);
        var nodeC = new NodeC(arrivalC1, arrivalC2);

        var waiting = new WaitingTimeStatistics(
                nodeB.queueBC1(), nodeB.queueBC2(), warmupMs
        );
        var engine = new SimulationEngine(
                List.of(generator, nodeA.object(), nodeB.object(), nodeC.object()),
                seed,
                waiting::onTransitionStart
        );

        engine.runUntil(warmupMs);
        int rejectedAtStart = nodeB.rejectedPackets();
        int activationsAtStart = nodeB.reserveActivations();

        var statistics = new QueueStatistics(BUFFER_CAPACITY_B);
        engine.runUntil(warmupMs + durationMs, elapsedMs -> statistics.record(
                elapsedMs,
                nodeB.queuedPackets(),
                nodeB.isReserveOn()
        ));

        return new RunResult(
                statistics.meanQueue(),
                statistics.maxQueue(),
                statistics.reserveProbability(),
                waiting.meanWaitMs(),
                nodeB.rejectedPackets() - rejectedAtStart,
                nodeB.reserveActivations() - activationsAtStart
        );
    }

    private static void printSummary(int threshold, List<RunResult> results) {
        System.out.printf("%nThreshold = %d | Runs = %d%n", threshold, results.size());

        printInterval("Mean queue B (packets)", results, RunResult::meanQueue);
        printInterval("Mean wait B (ms)", results, RunResult::meanWaitMs);
        printInterval("Reserve time share (%)", results, r -> 100 * r.reserveShare());

        int maxQueue = results.stream().mapToInt(RunResult::maxQueue).max().orElseThrow();
        long runsWithLosses = results.stream().filter(r -> r.rejectedAtB() > 0).count();
        long rejected = results.stream().mapToLong(RunResult::rejectedAtB).sum();
        long activations = results.stream().mapToLong(RunResult::reserveActivations).sum();

        System.out.println("Largest observed queue B = " + maxQueue);
        System.out.println("Runs with B losses = " + runsWithLosses + "/" + results.size());
        System.out.println("Total rejected at B = " + rejected);
        System.out.println("Total reserve activations = " + activations);
    }

    private static void printInterval(
            String label, List<RunResult> results, ToDoubleFunction<RunResult> metric
    ) {
        double mean = results.stream().mapToDouble(metric).average().orElseThrow();

        double sumSquaredDifferences = 0;
        for (RunResult result : results) {
            double difference = metric.applyAsDouble(result) - mean;
            sumSquaredDifferences += difference * difference;
        }

        int n = results.size();
        double standardDeviation = Math.sqrt(sumSquaredDifferences / (n - 1));
        double margin = T_CRITICAL * standardDeviation / Math.sqrt(n);

        System.out.printf(Locale.ROOT, "%s = %.4f | 95%% CI [%.4f, %.4f]%n",
                label, mean, mean - margin, mean + margin);
    }

    private static void checkWarmup(long[] seeds) {
        int threshold = 20;
        double windowMs = 5_000;
        double referenceStartMs = 30_000;

        RunResult[] reference = new RunResult[seeds.length];
        for (int i = 0; i < seeds.length; i++) {
            reference[i] = run(threshold, referenceStartMs, windowMs, seeds[i]);
        }

        System.out.println("\nWarm-up check | threshold = 20 | reference = 30-35 s");
        System.out.println("Window (s) | Queue difference [95% CI] | Reserve difference (pp) [95% CI]");

        for (int startSeconds : new int[]{0, 2, 5, 10, 15, 20}) {
            double[] queueDifferences = new double[seeds.length];
            double[] reserveDifferences = new double[seeds.length];

            for (int i = 0; i < seeds.length; i++) {
                RunResult current = run(
                        threshold, startSeconds * 1_000.0, windowMs, seeds[i]
                );

                queueDifferences[i] = current.meanQueue() - reference[i].meanQueue();
                reserveDifferences[i] = 100 * (
                        current.reserveShare() - reference[i].reserveShare()
                );
            }

            System.out.printf(Locale.ROOT, "%2d-%2d | %s | %s%n",
                    startSeconds, startSeconds + 5,
                    formatDifferenceInterval(queueDifferences),
                    formatDifferenceInterval(reserveDifferences));
        }
    }

    private static String formatDifferenceInterval(double[] differences) {
        double sum = 0;
        for (double difference : differences) {
            sum += difference;
        }
        double mean = sum / differences.length;

        double sumSquaredDifferences = 0;
        for (double difference : differences) {
            double deviation = difference - mean;
            sumSquaredDifferences += deviation * deviation;
        }

        int n = differences.length;
        double standardError = Math.sqrt(sumSquaredDifferences / (n - 1) / n);
        double margin = T_CRITICAL * standardError;

        return String.format(Locale.ROOT, "%+.4f [%+.4f, %+.4f]",
                mean, mean - margin, mean + margin);
    }
}