package ua.kpi.hrabenko.b3.petri;

import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.SplittableRandom;
import java.util.function.DoubleConsumer;
import java.util.function.ObjDoubleConsumer;

public final class SimulationEngine {
    private record Completion(double time, long sequence, Transition transition) {}
    private final ObjDoubleConsumer<Transition> observeStart;

    private final List<PetriObject> objects;
    private final SplittableRandom conflictRandom;
    private final Map<Transition, SplittableRandom> delayRandoms = new IdentityHashMap<>();
    private final PriorityQueue<Completion> calendar = new PriorityQueue<>(
            Comparator.comparingDouble(Completion::time)
                    .thenComparingLong(Completion::sequence)
    );

    private double time;
    private long sequence;

    public SimulationEngine(List<PetriObject> objects, long seed) {
        this(objects, seed, (transition, timeMs) -> {});
    }

    public SimulationEngine(
            List<PetriObject> objects,
            long seed,
            ObjDoubleConsumer<Transition> observeStart
    ) {
        this.objects = List.copyOf(objects);
        this.observeStart = observeStart;

        SplittableRandom random = new SplittableRandom(seed);
        conflictRandom = random.split();

        for (PetriObject object : this.objects) {
            for (Transition transition : object.transitions()) {
                if (delayRandoms.putIfAbsent(transition, random.split()) != null) {
                    throw new IllegalArgumentException(
                            "Transition is already registered: " + transition.name());
                }
            }
        }
    }

    public void runUntil(double endTime) {
        runUntil(endTime, elapsedMs -> {});
    }

    public void runUntil(double endTime, DoubleConsumer observeInterval) {
        if (!Double.isFinite(endTime) || endTime < time) {
            throw new IllegalArgumentException("Invalid simulation end time");
        }

        while (time < endTime) {
            while (!calendar.isEmpty() && calendar.peek().time() == time) {
                calendar.remove().transition().complete();
            }

            fireEnabledTransitions();

            double nextTime = calendar.isEmpty()
                    ? endTime
                    : Math.min(calendar.peek().time(), endTime);

            observeInterval.accept(nextTime - time);
            time = nextTime;
        }
    }

    private void fireEnabledTransitions() {
        Transition transition = selectTransition();
        while (transition != null) {
            double delay = transition.delay().sample(delayRandoms.get(transition));
            transition.start();
            observeStart.accept(transition, time);

            if (delay == 0) {
                transition.complete();
            } else {
                calendar.add(new Completion(time + delay, sequence++, transition));
            }

            transition = selectTransition();
        }
    }

    private Transition selectTransition() {
        Transition selected = null;
        int ties = 0;

        for (PetriObject object : objects) {
            for (Transition candidate : object.transitions()) {
                if (!candidate.isEnabled()) {
                    continue;
                }

                if (selected == null || candidate.priority() > selected.priority()) {
                    selected = candidate;
                    ties = 1;
                } else if (candidate.priority() == selected.priority()) {
                    ties++;
                    if (conflictRandom.nextInt(ties) == 0) {
                        selected = candidate;
                    }
                }
            }
        }

        return selected;
    }
}