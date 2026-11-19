package ua.kpi.hrabenko.b3.petri;

import java.util.Objects;

public record Arc(Place place, int weight) {
    public Arc {
        Objects.requireNonNull(place);
        if (weight <= 0) {
            throw new IllegalArgumentException("Arc weight must be positive");
        }
    }

    public boolean hasEnoughTokens() {
        return place.marking() >= weight;
    }
}