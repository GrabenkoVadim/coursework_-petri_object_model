package ua.kpi.hrabenko.b3.model;

import java.util.List;

import ua.kpi.hrabenko.b3.petri.Arc;
import ua.kpi.hrabenko.b3.petri.Delay;
import ua.kpi.hrabenko.b3.petri.PetriObject;
import ua.kpi.hrabenko.b3.petri.Place;
import ua.kpi.hrabenko.b3.petri.Transition;

public final class NodeA {
    private static final Delay INSTANT = new Delay(0, 0);

    private final Place queue = new Place("Queue A", 0);
    private final Place freeSlots;
    private final Place rejected = new Place("Rejected at A", 0);
    private final PetriObject object;

    public NodeA(Place arrivalA, Place arrivalB1, Place arrivalB2) {
        this(arrivalA, arrivalB1, arrivalB2, 20, new Delay(20, 0), new Delay(20, 5));
    }

    public NodeA(Place arrivalA, Place arrivalB1, Place arrivalB2, int capacity, Delay ab1Delay, Delay ab2Delay) {
        freeSlots = new Place("Free slots A", capacity);
        Transition admit = new Transition(
                "Admit at A",
                50,
                INSTANT,
                List.of(new Arc(arrivalA, 1), new Arc(freeSlots, 1)),
                List.of(),
                List.of(new Arc(queue, 1))
        );

        Transition reject = new Transition(
                "Reject at A",
                40,
                INSTANT,
                List.of(new Arc(arrivalA, 1)),
                List.of(),
                List.of(new Arc(rejected, 1))
        );

        Place ab1Free = new Place("AB1 free", 1);
        Place ab2Free = new Place("AB2 free", 1);
        Place ab1Start = new Place("Start AB1", 0);
        Place ab2Start = new Place("Start AB2", 0);

        object = new PetriObject("Node A", List.of(
                admit,
                reject,
                dispatch("AB1", ab1Free, ab1Start),
                transmit("AB1", ab1Free, ab1Start, arrivalB1, ab1Delay),
                dispatch("AB2", ab2Free, ab2Start),
                transmit("AB2", ab2Free, ab2Start, arrivalB2, ab2Delay)
        ));
    }

    private Transition dispatch(String line, Place lineFree, Place start) {
        return new Transition(
                "Dispatch " + line,
                10,
                INSTANT,
                List.of(new Arc(queue, 1), new Arc(lineFree, 1)),
                List.of(),
                List.of(new Arc(freeSlots, 1), new Arc(start, 1))
        );
    }

    private Transition transmit(
            String line, Place lineFree, Place start, Place arrivalB, Delay delay
    ) {
        return new Transition(
                "Transmit " + line,
                25,
                delay,
                List.of(new Arc(start, 1)),
                List.of(),
                List.of(new Arc(lineFree, 1), new Arc(arrivalB, 1))
        );
    }

    public PetriObject object() {
        return object;
    }

    public int queuedPackets() {
        return queue.marking();
    }

    public int rejectedPackets() {
        return rejected.marking();
    }
}