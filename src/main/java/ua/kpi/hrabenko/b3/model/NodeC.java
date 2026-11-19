package ua.kpi.hrabenko.b3.model;

import java.util.List;

import ua.kpi.hrabenko.b3.petri.Arc;
import ua.kpi.hrabenko.b3.petri.Delay;
import ua.kpi.hrabenko.b3.petri.PetriObject;
import ua.kpi.hrabenko.b3.petri.Place;
import ua.kpi.hrabenko.b3.petri.Transition;

public final class NodeC {
    private final Place delivered1 = new Place("Delivered through BC1", 0);
    private final Place delivered2 = new Place("Delivered through BC2", 0);
    private final PetriObject object;

    public NodeC(Place arrivalC1, Place arrivalC2) {
        object = new PetriObject("Node C", List.of(
                receive("BC1", arrivalC1, delivered1),
                receive("BC2", arrivalC2, delivered2)
        ));
    }

    private static Transition receive(String line, Place arrival, Place delivered) {
        return new Transition(
                "Receive from " + line,
                45,
                new Delay(0, 0),
                List.of(new Arc(arrival, 1)),
                List.of(),
                List.of(new Arc(delivered, 1))
        );
    }

    public PetriObject object() {
        return object;
    }

    public int deliveredThroughBC1() {
        return delivered1.marking();
    }

    public int deliveredThroughBC2() {
        return delivered2.marking();
    }

    public int deliveredPackets() {
        return deliveredThroughBC1() + deliveredThroughBC2();
    }
}