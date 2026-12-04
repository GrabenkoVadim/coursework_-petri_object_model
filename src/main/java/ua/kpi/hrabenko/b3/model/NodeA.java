package ua.kpi.hrabenko.b3.model;

import ua.kpi.hrabenko.b3.petri.Delay;
import ua.kpi.hrabenko.b3.petri.PetriObject;
import ua.kpi.hrabenko.b3.petri.Place;

public final class NodeA {
    private final Place queue = new Place("Queue A", 0);
    private final BufferNode buffer;
    private final PetriObject object;

    public NodeA(Place arrivalA, Place arrivalB1, Place arrivalB2) {
        this(arrivalA, arrivalB1, arrivalB2, 20, new Delay(20, 0), new Delay(20, 5));
    }

    public NodeA(Place arrivalA, Place arrivalB1, Place arrivalB2, int capacity,
                 Delay ab1Delay, Delay ab2Delay) {
        buffer = new BufferNode("A", capacity);
        buffer.addInput("at A", arrivalA, queue);
        buffer.addLine("AB1", queue, arrivalB1, ab1Delay, null, null, null);
        buffer.addLine("AB2", queue, arrivalB2, ab2Delay, null, null, null);
        object = buffer.object();
    }

    public PetriObject object() { return object; }
    public int queuedPackets() { return queue.marking(); }
    public int rejectedPackets() { return buffer.rejected.marking(); }
}
