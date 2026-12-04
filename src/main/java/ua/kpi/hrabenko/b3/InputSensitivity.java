package ua.kpi.hrabenko.b3;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import ua.kpi.hrabenko.b3.model.Configuration;
import ua.kpi.hrabenko.b3.petri.Delay;

/** Paired one-factor-at-a-time verification against the B3 baseline. */
public final class InputSensitivity {
    private record Scenario(String input, int level, Configuration config) {}

    public static void main(String[] args) throws Exception {
        Path output = Path.of("results/input-sensitivity.csv");
        Files.createDirectories(output.getParent());
        long[] seeds = Main.seeds();
        List<RunResult> baseline = run(Configuration.baseline(20), seeds);
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(output, StandardCharsets.UTF_8))) {
            out.println("input,level,output,n,baseline_mean,scenario_mean,paired_difference,ci_low,ci_high");
            for (Scenario scenario : scenarios()) {
                List<RunResult> alternative = run(scenario.config(), seeds);
                for (String metric : baseline.getFirst().metrics().keySet()) {
                    double[] base = baseline.stream().mapToDouble(r -> r.metrics().get(metric)).toArray();
                    double[] varied = alternative.stream().mapToDouble(r -> r.metrics().get(metric)).toArray();
                    write(out, scenario, metric, base, varied);
                }
                for (int q = 0; q <= Math.max(25, scenario.config().capacityB()); q++) {
                    final int length = q;
                    write(out, scenario, "queue_probability_" + q,
                            baseline.stream().mapToDouble(r -> probability(r, length)).toArray(),
                            alternative.stream().mapToDouble(r -> probability(r, length)).toArray());
                }
                out.flush();
            }
        }
    }

    private static double probability(RunResult result, int length) {
        double[] probabilities = result.queueProbabilities();
        return length < probabilities.length ? probabilities[length] : 0;
    }

    private static List<RunResult> run(Configuration c, long[] seeds) {
        return Arrays.stream(seeds)
                .mapToObj(seed -> Main.run(c, Main.WARMUP_MS, Main.DURATION_MS, seed))
                .toList();
    }

    private static void write(PrintWriter out, Scenario scenario, String metric, double[] base, double[] varied) {
        double[] differences = new double[base.length];
        for (int i = 0; i < base.length; i++) differences[i] = varied[i] - base[i];
        Main.Interval interval = Main.interval(differences);
        out.printf(Locale.ROOT, "%s,%d,%s,%d,%.10f,%.10f,%.10f,%.10f,%.10f%n",
                scenario.input(), scenario.level(), metric, base.length,
                Arrays.stream(base).average().orElseThrow(), Arrays.stream(varied).average().orElseThrow(),
                interval.mean(), interval.mean() - interval.halfWidth(), interval.mean() + interval.halfWidth());
    }

    private static List<Scenario> scenarios() {
        Configuration b = Configuration.baseline(20);
        List<Scenario> scenarios = new ArrayList<>();
        for (int delta : new int[]{-1, 1}) {
            scenarios.add(new Scenario("capacity_A", 20 + delta, new Configuration(20 + delta, 25, 20,
                    b.arrivals(), b.ab1(), b.ab2(), b.bc1(), b.bc2(), b.fast())));
            scenarios.add(new Scenario("capacity_B", 25 + delta, new Configuration(20, 25 + delta, 20,
                    b.arrivals(), b.ab1(), b.ab2(), b.bc1(), b.bc2(), b.fast())));
            scenarios.add(new Scenario("threshold", 20 + delta, Configuration.baseline(20 + delta)));
            varyDelay(scenarios, b, delta, 0, "arrival");
            varyDelay(scenarios, b, delta, 1, "AB1");
            varyDelay(scenarios, b, delta, 2, "AB2");
            varyDelay(scenarios, b, delta, 3, "BC1");
            varyDelay(scenarios, b, delta, 4, "BC2");
            varyDelay(scenarios, b, delta, 5, "fast");
        }
        return scenarios;
    }

    private static void varyDelay(List<Scenario> scenarios, Configuration baseline, int delta, int index, String name) {
        Delay[] original = {baseline.arrivals(), baseline.ab1(), baseline.ab2(),
                baseline.bc1(), baseline.bc2(), baseline.fast()};
        int center = (int) original[index].center();
        int spread = (int) original[index].spread();
        Delay[] changed = original.clone();
        changed[index] = new Delay(center + delta, spread);
        scenarios.add(new Scenario(name + "_center_ms", center + delta, withDelays(changed)));
        if (spread > 0) {
            changed[index] = new Delay(center, spread + delta);
            scenarios.add(new Scenario(name + "_spread_ms", spread + delta, withDelays(changed)));
        }
    }

    private static Configuration withDelays(Delay[] d) {
        return new Configuration(20, 25, 20, d[0], d[1], d[2], d[3], d[4], d[5]);
    }
}
