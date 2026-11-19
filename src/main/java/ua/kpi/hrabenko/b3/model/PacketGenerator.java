package ua.kpi.hrabenko.b3.model;

import java.util.List;

import ua.kpi.hrabenko.b3.petri.Arc;
import ua.kpi.hrabenko.b3.petri.Delay;
import ua.kpi.hrabenko.b3.petri.PetriObject;
import ua.kpi.hrabenko.b3.petri.Place;
import ua.kpi.hrabenko.b3.petri.Transition;

public final class PacketGenerator {
    private PacketGenerator() {
    }

    public static PetriObject create(Place arrivalA, Place generated, Delay interval) {
        Place clock = new Place("Generator clock", 1);

        Transition generate = new Transition(
                "Generate packet",
                5,
                interval,
                List.of(new Arc(clock, 1)),
                List.of(),
                List.of(new Arc(clock, 1), new Arc(arrivalA, 1), new Arc(generated, 1))
        );

        return new PetriObject("Packet generator", List.of(generate));
    }
}