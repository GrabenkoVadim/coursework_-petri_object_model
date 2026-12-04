package ua.kpi.hrabenko.b3.petri;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

public record Transition(
        String name,
        int priority,
        Delay delay,
        List<Arc> inputs,
        List<Arc> reads,
        List<Arc> outputs,
        List<Arc> startOutputs,
        List<Arc> inhibitors
) {
    public Transition(String name, int priority, Delay delay, List<Arc> inputs,
                      List<Arc> reads, List<Arc> outputs) {
        this(name, priority, delay, inputs, reads, outputs, List.of(), List.of());
    }

    public Transition {
        Objects.requireNonNull(name);
        Objects.requireNonNull(delay);

        inputs = List.copyOf(inputs);
        reads = List.copyOf(reads);
        outputs = List.copyOf(outputs);
        startOutputs = List.copyOf(startOutputs);
        inhibitors = List.copyOf(inhibitors);

        var inputPlaces = new HashSet<Place>();
        for (Arc arc : inputs) {
            if (!inputPlaces.add(arc.place())) {
                throw new IllegalArgumentException(
                        "Combine input arcs from the same place into one weighted arc");
            }
        }
    }

    public boolean isEnabled() {
        return inputs.stream().allMatch(Arc::hasEnoughTokens)
                && reads.stream().allMatch(Arc::hasEnoughTokens)
                && inhibitors.stream().noneMatch(Arc::hasEnoughTokens);
    }

    public void start() {
        if (!isEnabled()) {
            throw new IllegalStateException("Transition is disabled: " + name);
        }
        for (Arc arc : inputs) {
            arc.place().removeTokens(arc.weight());
        }
        for (Arc arc : startOutputs) {
            arc.place().addTokens(arc.weight());
        }
    }

    public void complete() {
        for (Arc arc : outputs) {
            arc.place().addTokens(arc.weight());
        }
    }
}
