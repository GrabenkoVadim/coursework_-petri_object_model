package ua.kpi.hrabenko.b3.model;

import java.util.ArrayList;
import java.util.List;

import ua.kpi.hrabenko.b3.petri.Arc;
import ua.kpi.hrabenko.b3.petri.Delay;
import ua.kpi.hrabenko.b3.petri.PetriObject;
import ua.kpi.hrabenko.b3.petri.Place;
import ua.kpi.hrabenko.b3.petri.Transition;

public final class NodeB {
    private static final Delay INSTANT = new Delay(0, 0);
    private final Delay fastDelay;

    private final Place queueBC1 = new Place("Queue BC1", 0);
    private final Place queueBC2 = new Place("Queue BC2", 0);

    private final Place freeSlots;
    private final Place occupiedSlots = new Place("Occupied slots B", 0);
    private final Place reserveOff = new Place("Reserve off", 1);
    private final Place reserveOn = new Place("Reserve on", 0);
    private final Place activations = new Place("Reserve activations", 0);
    private final Place rejected = new Place("Rejected at B", 0);
    private final PetriObject object;

    public NodeB(
            Place arrivalB1, Place arrivalB2,
            Place arrivalC1, Place arrivalC2,
            int threshold

    ) {
        this(arrivalB1, arrivalB2, arrivalC1, arrivalC2, threshold, 25,
                new Delay(25, 3), new Delay(25, 0), new Delay(15, 0));
    }

    public NodeB(Place arrivalB1, Place arrivalB2, Place arrivalC1, Place arrivalC2,
                 int threshold, int capacity, Delay bc1Delay, Delay bc2Delay, Delay fastDelay) {
        this.fastDelay = fastDelay;
        freeSlots = new Place("Free slots B", capacity);
        if (threshold < 1 || threshold > capacity + 1) {
            throw new IllegalArgumentException("Threshold must be between 1 and capacity + 1");
        }

        var transitions = new ArrayList<Transition>();

        addRoute(transitions, "BC1", arrivalB1, queueBC1, arrivalC1, bc1Delay);
        addRoute(transitions, "BC2", arrivalB2, queueBC2, arrivalC2, bc2Delay);
        if (threshold <= capacity) {
            transitions.add(new Transition(
                    "Enable reserve", 30, INSTANT,
                    List.of(new Arc(reserveOff, 1)),
                    List.of(new Arc(occupiedSlots, threshold)),
                    List.of(new Arc(reserveOn, 1), new Arc(activations, 1))
            ));

            transitions.add(new Transition(
                    "Disable reserve", 30, INSTANT,
                    List.of(new Arc(reserveOn, 1)),
                    List.of(new Arc(freeSlots, capacity - threshold + 1)),
                    List.of(new Arc(reserveOff, 1))
            ));
        }

        object = new PetriObject("Node B", transitions);
    }

    private void addRoute(
            List<Transition> transitions, String line,
            Place arrival, Place queue, Place destination, Delay normalDelay
    ) {
        Place lineFree = new Place(line + " free", 1);
        Place normalStart = new Place("Start " + line, 0);
        Place fastStart = new Place("Start fast " + line, 0);

        transitions.add(new Transition(
                "Admit to " + line, 50, INSTANT,
                List.of(new Arc(arrival, 1), new Arc(freeSlots, 1)),
                List.of(),
                List.of(new Arc(queue, 1), new Arc(occupiedSlots, 1))
        ));

        transitions.add(new Transition(
                "Reject for " + line, 40, INSTANT,
                List.of(new Arc(arrival, 1)),
                List.of(),
                List.of(new Arc(rejected, 1))
        ));

        List<Arc> dispatchInputs = List.of(
                new Arc(queue, 1), new Arc(occupiedSlots, 1), new Arc(lineFree, 1)
        );

        transitions.add(new Transition(
                "Dispatch " + line, 20, INSTANT,
                dispatchInputs,
                List.of(new Arc(reserveOff, 1)),
                List.of(new Arc(freeSlots, 1), new Arc(normalStart, 1))
        ));

        transitions.add(new Transition(
                "Dispatch fast " + line, 20, INSTANT,
                dispatchInputs,
                List.of(new Arc(reserveOn, 1)),
                List.of(new Arc(freeSlots, 1), new Arc(fastStart, 1))
        ));

        List<Arc> transmissionOutputs = List.of(
                new Arc(lineFree, 1), new Arc(destination, 1)
        );

        transitions.add(new Transition(
                "Transmit " + line, 25, normalDelay,
                List.of(new Arc(normalStart, 1)),
                List.of(),
                transmissionOutputs
        ));

        transitions.add(new Transition(
                "Transmit fast " + line, 25, fastDelay,
                List.of(new Arc(fastStart, 1)),
                List.of(),
                transmissionOutputs
        ));
    }

    public PetriObject object() {
        return object;
    }

    public int queuedPackets() {
        return occupiedSlots.marking();
    }

    public int rejectedPackets() {
        return rejected.marking();
    }

    public boolean isReserveOn() {
        return reserveOn.marking() == 1;
    }

    public int reserveActivations() {
        return activations.marking();
    }

    public Place queueBC1() {
        return queueBC1;
    }

    public Place queueBC2() {
        return queueBC2;
    }
}