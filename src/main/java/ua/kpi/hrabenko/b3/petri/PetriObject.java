package ua.kpi.hrabenko.b3.petri;

import java.util.List;
import java.util.Objects;

public record PetriObject(String name, List<Transition> transitions) {
    public PetriObject {
        Objects.requireNonNull(name);
        transitions = List.copyOf(transitions);
    }
}