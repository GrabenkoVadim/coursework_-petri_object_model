package ua.kpi.hrabenko.b3.petri;

import java.util.*;
import java.util.function.ObjDoubleConsumer;

public final class PetriObject {
    private record Completion(double time, long sequence, Transition transition) {}
    private final String name;
    private final List<Transition> transitions;
    private final List<Place> places;
    private final PriorityQueue<Completion> calendar = new PriorityQueue<>(
            Comparator.comparingDouble(Completion::time).thenComparingLong(Completion::sequence));
    private final Map<Transition, SplittableRandom> delayRandoms = new IdentityHashMap<>();
    private SplittableRandom conflictRandom;
    private long sequence;

    public PetriObject(String name, List<Transition> transitions) {
        this.name = Objects.requireNonNull(name);
        this.transitions = List.copyOf(transitions);
        Set<Place> unique = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Place> ordered = new ArrayList<>();
        for (Transition t : transitions) {
            for (List<Arc> arcs : List.of(t.inputs(), t.reads(), t.outputs())) {
                for (Arc a : arcs) if (unique.add(a.place())) ordered.add(a.place());
            }
        }
        places = List.copyOf(ordered);
    }
    public String name() { return name; }
    public List<Transition> transitions() { return transitions; }
    public List<Place> places() { return places; }
    public double nextEventTime() { return calendar.isEmpty() ? Double.POSITIVE_INFINITY : calendar.peek().time(); }
    public long pendingCount(Transition transition) {
        return calendar.stream().filter(c -> c.transition() == transition).count();
    }
    public long pendingCount() { return calendar.size(); }
    public Place place(String name) {
        return places.stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow();
    }
    void initialize(SplittableRandom random) {
        if (conflictRandom != null) throw new IllegalStateException("Object already belongs to an engine");
        conflictRandom = random.split();
        for (Transition t : transitions) delayRandoms.put(t, random.split());
    }
    public boolean hasEnabledTransitions() {
        return transitions.stream().anyMatch(Transition::isEnabled);
    }
    void outputStateTransformation(double time, ObjDoubleConsumer<Transition> observeComplete) {
        while (nextEventTime() == time) {
            Transition t = calendar.remove().transition();
            t.complete();
            observeComplete.accept(t, time);
        }
    }
    void inputStateTransformation(double time, ObjDoubleConsumer<Transition> observeStart,
                                   ObjDoubleConsumer<Transition> observeComplete) {
        int firings = 0;
        for (Transition t = selectTransition(); t != null; t = selectTransition()) {
            if (++firings > 1_000_000) throw new IllegalStateException("Non-terminating instantaneous cycle in " + name);
            double delay = t.delay().sample(delayRandoms.get(t));
            t.start();
            observeStart.accept(t, time);
            if (delay == 0) {
                t.complete();
                observeComplete.accept(t, time);
            } else {
                double completion = time + delay;
                if (!Double.isFinite(completion) || completion <= time)
                    throw new IllegalStateException("Delay does not advance time");
                calendar.add(new Completion(completion, sequence++, t));
            }
        }
    }
    private Transition selectTransition() {
        Transition selected = null;
        int ties = 0;
        for (Transition t : transitions) {
            if (!t.isEnabled()) continue;
            if (selected == null || t.priority() > selected.priority()) {
                selected = t; ties = 1;
            } else if (t.priority() == selected.priority() && conflictRandom.nextInt(++ties) == 0) {
                selected = t;
            }
        }
        return selected;
    }
}
