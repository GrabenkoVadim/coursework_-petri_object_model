package ua.kpi.hrabenko.b3.model;
import ua.kpi.hrabenko.b3.petri.Delay;
import java.util.Objects;
public record Configuration(int capacityA, int capacityB, int threshold, Delay arrivals,
                            Delay ab1, Delay ab2, Delay bc1, Delay bc2, Delay fast) {
    public Configuration {
        if (capacityA < 1 || capacityB < 1 || threshold < 1 || threshold > capacityB + 1)
            throw new IllegalArgumentException("Invalid capacity or threshold");
        for (Delay d : new Delay[]{arrivals, ab1, ab2, bc1, bc2, fast}) {
            Objects.requireNonNull(d);
            if (d.center() <= d.spread()) throw new IllegalArgumentException("Physical durations must be positive");
        }
    }
    public static Configuration baseline(int threshold) {
        return new Configuration(20, 25, threshold, new Delay(10,5), new Delay(20,0),
                new Delay(20,5), new Delay(25,3), new Delay(25,0), new Delay(15,0));
    }
}
