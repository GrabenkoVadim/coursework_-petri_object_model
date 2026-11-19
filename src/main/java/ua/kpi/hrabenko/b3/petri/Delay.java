package ua.kpi.hrabenko.b3.petri;

import java.util.SplittableRandom;

public record Delay(double center, double spread) {
    public Delay {
        if (!Double.isFinite(center) || !Double.isFinite(spread)
                || spread < 0 || center < spread
                || !Double.isFinite(center + spread)) {
            throw new IllegalArgumentException("Invalid delay parameters");
        }
    }

    public double sample(SplittableRandom random) {
        if (spread == 0) {
            return center;
        }
        return random.nextDouble(center - spread, center + spread);
    }
}