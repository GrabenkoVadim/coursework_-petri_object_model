package ua.kpi.hrabenko.b3.model;

import ua.kpi.hrabenko.b3.petri.Delay;
import ua.kpi.hrabenko.b3.petri.PetriObject;
import ua.kpi.hrabenko.b3.petri.Place;

public final class NodeB {
    private final Place queueBC1 = new Place("Queue BC1", 0);
    private final Place queueBC2 = new Place("Queue BC2", 0);
    private final Place reserveOff = new Place("Reserve off", 1);
    private final Place reserveOn = new Place("Reserve on", 0);
    private final Place activations = new Place("Reserve activations", 0);
    private final BufferNode buffer;
    private final PetriObject object;

    public NodeB(Place arrivalB1, Place arrivalB2, Place arrivalC1, Place arrivalC2,
                 int threshold) {
        this(arrivalB1, arrivalB2, arrivalC1, arrivalC2, threshold, 25,
                new Delay(25, 3), new Delay(25, 0), new Delay(15, 0));
    }

    public NodeB(Place arrivalB1, Place arrivalB2, Place arrivalC1, Place arrivalC2,
                 int threshold, int capacity, Delay bc1Delay, Delay bc2Delay, Delay fastDelay) {
        if (threshold < 1 || threshold > capacity + 1)
            throw new IllegalArgumentException("Threshold must be between 1 and capacity + 1");
        buffer = new BufferNode("B", capacity);
        buffer.addInput("to BC1", arrivalB1, queueBC1);
        buffer.addInput("to BC2", arrivalB2, queueBC2);
        buffer.addLine("BC1", queueBC1, arrivalC1, bc1Delay, reserveOff, reserveOn, fastDelay);
        buffer.addLine("BC2", queueBC2, arrivalC2, bc2Delay, reserveOff, reserveOn, fastDelay);
        if (threshold <= capacity) buffer.addReserve(capacity, threshold, reserveOff, reserveOn, activations);
        object = buffer.object();
    }

    public PetriObject object() { return object; }
    public int queuedPackets() { return queueBC1.marking() + queueBC2.marking(); }
    public int rejectedPackets() { return buffer.rejected.marking(); }
    public boolean isReserveOn() { return reserveOn.marking() == 1; }
    public int reserveActivations() { return activations.marking(); }
    public Place queueBC1() { return queueBC1; }
    public Place queueBC2() { return queueBC2; }
}
