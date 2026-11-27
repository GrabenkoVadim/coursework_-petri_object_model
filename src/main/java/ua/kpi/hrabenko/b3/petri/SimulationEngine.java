package ua.kpi.hrabenko.b3.petri;

import java.util.*;
import java.util.function.DoubleConsumer;
import java.util.function.ObjDoubleConsumer;

public final class SimulationEngine {
    private final List<PetriObject> objects;
    private final SplittableRandom objectRandom;
    private final ObjDoubleConsumer<Transition> observeStart, observeComplete;
    private DoubleConsumer observeState = time -> {};
    private double time;

    public SimulationEngine(List<PetriObject> objects, long seed) {
        this(objects, seed, (transition, t) -> {});
    }
    public SimulationEngine(List<PetriObject> objects, long seed,
                            ObjDoubleConsumer<Transition> observeStart) {
        this(objects, seed, observeStart, (transition, t) -> {});
    }
    public SimulationEngine(List<PetriObject> objects, long seed,
                            ObjDoubleConsumer<Transition> observeStart,
                            ObjDoubleConsumer<Transition> observeComplete) {
        this.objects = List.copyOf(objects);
        this.observeStart = Objects.requireNonNull(observeStart);
        this.observeComplete = Objects.requireNonNull(observeComplete);
        SplittableRandom random = new SplittableRandom(seed);
        objectRandom = random.split();
        Set<PetriObject> uniqueObjects = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Transition> uniqueTransitions = Collections.newSetFromMap(new IdentityHashMap<>());
        for (PetriObject object : objects) {
            if (!uniqueObjects.add(object)) throw new IllegalArgumentException("Duplicate object");
            for (Transition t : object.transitions()) if (!uniqueTransitions.add(t))
                throw new IllegalArgumentException("Transition belongs to two objects: " + t.name());
            object.initialize(random.split());
        }
    }
    public double time() { return time; }
    public List<PetriObject> objects() { return objects; }
    public void onStableState(DoubleConsumer observer) { observeState = Objects.requireNonNull(observer); }
    public void runUntil(double endTime) { runUntil(endTime, elapsed -> {}); }

    /** Simulates [currentTime, endTime); events at endTime are deferred to continuation. */
    public void runUntil(double endTime, DoubleConsumer observeInterval) {
        if (!Double.isFinite(endTime) || endTime < time)
            throw new IllegalArgumentException("Invalid simulation end time");
        while (time < endTime) {
            if (objects.stream().anyMatch(o -> o.nextEventTime() == time)) {
                for (PetriObject object : shuffledObjects())
                    object.outputStateTransformation(time, observeComplete);
            }
            int passes = 0;
            while (objects.stream().anyMatch(PetriObject::hasEnabledTransitions)) {
                if (++passes > 1_000_000) throw new IllegalStateException("Instantaneous cycle between objects");
                for (PetriObject object : shuffledObjects()) {
                    if (object.hasEnabledTransitions())
                        object.inputStateTransformation(time, observeStart, observeComplete);
                }
            }
            observeState.accept(time);
            double nextTime = endTime;
            for (PetriObject object : objects) nextTime = Math.min(nextTime, object.nextEventTime());
            if (nextTime <= time) throw new IllegalStateException("Non-increasing model time");
            observeInterval.accept(nextTime - time);
            time = nextTime;
        }
    }
    private List<PetriObject> shuffledObjects() {
        List<PetriObject> order = new ArrayList<>(objects);
        for (int i = order.size() - 1; i > 0; i--) Collections.swap(order, i, objectRandom.nextInt(i + 1));
        return order;
    }
}
