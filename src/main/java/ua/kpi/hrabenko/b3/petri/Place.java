package ua.kpi.hrabenko.b3.petri;

import java.util.Objects;

public final class Place {
    private final String name;
    private int marking;

    public Place(String name, int initialMarking) {
        if (initialMarking < 0) {
            throw new IllegalArgumentException("Initial marking cannot be negative");
        }
        this.name = Objects.requireNonNull(name);
        this.marking = initialMarking;
    }

    public String name() {
        return name;
    }

    public int marking() {
        return marking;
    }

    public void addTokens(int count) {
        if (count <= 0) {
            throw new IllegalArgumentException("Token count must be positive");
        }
        marking = Math.addExact(marking, count);
    }

    public void removeTokens(int count) {
        if (count <= 0 || count > marking) {
            throw new IllegalArgumentException("Invalid token count for " + name);
        }
        marking -= count;
    }
}