package ua.kpi.hrabenko.b3.model;

import java.util.ArrayList;
import java.util.List;
import ua.kpi.hrabenko.b3.petri.Arc;
import ua.kpi.hrabenko.b3.petri.Delay;
import ua.kpi.hrabenko.b3.petri.PetriObject;
import ua.kpi.hrabenko.b3.petri.Place;
import ua.kpi.hrabenko.b3.petri.Transition;

/** Shared construction of a bounded buffer with one or more outgoing lines. */
final class BufferNode {
    private static final Delay INSTANT = new Delay(0, 0);
    final Place freeSlots;
    final Place rejected;
    private final String name;
    private final List<Transition> transitions = new ArrayList<>();

    BufferNode(String name, int capacity) {
        this.name = name;
        freeSlots = new Place("Free slots " + name, capacity);
        rejected = new Place("Rejected at " + name, 0);
    }

    void addInput(String label, Place arrival, Place queue) {
        transitions.add(new Transition("Admit " + label, 50, INSTANT,
                List.of(new Arc(arrival, 1), new Arc(freeSlots, 1)),
                List.of(), List.of(new Arc(queue, 1))));
        transitions.add(new Transition("Reject " + label, 40, INSTANT,
                List.of(new Arc(arrival, 1)), List.of(), List.of(new Arc(rejected, 1))));
    }

    void addLine(String line, Place queue, Place destination, Delay normal,
                 Place reserveOff, Place reserveOn, Delay fast) {
        Place free = new Place(line + " free", 1);
        addTransmission(line, queue, destination, free, normal, reserveOff);
        if (reserveOn != null)
            addTransmission("fast " + line, queue, destination, free, fast, reserveOn);
    }

    private void addTransmission(String label, Place queue, Place destination, Place free,
                                 Delay delay, Place mode) {
        transitions.add(new Transition("Transmit " + label, 20, delay,
                List.of(new Arc(queue, 1), new Arc(free, 1)),
                mode == null ? List.of() : List.of(new Arc(mode, 1)),
                List.of(new Arc(free, 1), new Arc(destination, 1)),
                List.of(new Arc(freeSlots, 1)), List.of()));
    }

    void addReserve(int capacity, int threshold, Place off, Place on, Place activations) {
        int firstNormalFreeCount = capacity - threshold + 1;
        Arc thresholdArc = new Arc(freeSlots, firstNormalFreeCount);
        transitions.add(new Transition("Enable reserve", 30, INSTANT, List.of(new Arc(off, 1)),
                List.of(), List.of(new Arc(on, 1), new Arc(activations, 1)),
                List.of(), List.of(thresholdArc)));
        transitions.add(new Transition("Disable reserve", 30, INSTANT, List.of(new Arc(on, 1)),
                List.of(thresholdArc), List.of(new Arc(off, 1))));
    }

    PetriObject object() {
        return new PetriObject("Node " + name, transitions);
    }
}
