package ua.kpi.hrabenko.b3.model;
import java.util.*;
import java.util.function.ObjDoubleConsumer;
import ua.kpi.hrabenko.b3.petri.*;
import ua.kpi.hrabenko.b3.statistics.WaitingTimeStatistics;

public final class SimulationModel {
    public final Configuration configuration;
    public final Place generated = new Place("Generated packets", 0);
    public final Place arrivalA = new Place("Arrival A", 0);
    public final Place arrivalB1 = new Place("Arrival B from AB1", 0);
    public final Place arrivalB2 = new Place("Arrival B from AB2", 0);
    public final Place arrivalC1 = new Place("Arrival C from BC1", 0);
    public final Place arrivalC2 = new Place("Arrival C from BC2", 0);
    public final NodeA nodeA;
    public final NodeB nodeB;
    public final NodeC nodeC;
    public final List<PetriObject> objects;
    public final WaitingTimeStatistics waiting;
    public final SimulationEngine engine;
    private long invariantChecks;
    public SimulationModel(Configuration c, long seed, double observationStart) {
        this(c, seed, observationStart, (t,time)->{}, (t,time)->{});
    }
    public SimulationModel(Configuration c, long seed, double observationStart,
                           ObjDoubleConsumer<Transition> start, ObjDoubleConsumer<Transition> complete) {
        configuration = c;
        PetriObject generator = PacketGenerator.create(arrivalA, generated, c.arrivals());
        nodeA = new NodeA(arrivalA, arrivalB1, arrivalB2, c.capacityA(), c.ab1(), c.ab2());
        nodeB = new NodeB(arrivalB1, arrivalB2, arrivalC1, arrivalC2, c.threshold(),
                c.capacityB(), c.bc1(), c.bc2(), c.fast());
        nodeC = new NodeC(arrivalC1, arrivalC2);
        objects = List.of(generator, nodeA.object(), nodeB.object(), nodeC.object());
        waiting = new WaitingTimeStatistics(nodeB.queueBC1(), nodeB.queueBC2(), observationStart);
        engine = new SimulationEngine(objects, seed, (t,time)->{waiting.onTransitionStart(t,time);start.accept(t,time);}, complete);
        engine.onStableState(time -> verify());
    }
    public long invariantChecks() { return invariantChecks; }
    public long inTransmission() {
        long n = 0;
        for (PetriObject o : objects) for (Transition t : o.transitions())
            if (t.name().startsWith("Transmit ")) n += o.pendingCount(t);
        return n;
    }
    public long inSystem() {
        long n = nodeA.queuedPackets() + nodeB.queuedPackets() + inTransmission();
        for (Place p : List.of(arrivalA, arrivalB1, arrivalB2, arrivalC1, arrivalC2)) n += p.marking();
        for (PetriObject o : objects) for (Place p : o.places())
            if (p.name().startsWith("Start ")) n += p.marking();
        return n;
    }
    public void verify() {
        invariantChecks++;
        check(nodeA.object().place("Free slots A").marking() + nodeA.queuedPackets() == configuration.capacityA(), "A capacity");
        check(nodeB.object().place("Free slots B").marking() + nodeB.queuedPackets() == configuration.capacityB(), "B capacity");
        check(nodeB.queueBC1().marking() + nodeB.queueBC2().marking() == nodeB.queuedPackets(), "B queue accounting");
        check(nodeB.object().place("Reserve on").marking() + nodeB.object().place("Reserve off").marking() == 1, "Reserve state");
        check(generated.marking() == inSystem() + nodeA.rejectedPackets() + nodeB.rejectedPackets() + nodeC.deliveredPackets(), "Packet balance");
        for (PetriObject o : List.of(nodeA.object(), nodeB.object())) {
            for (Place free : o.places()) if (free.name().endsWith(" free")) {
                String line = free.name().substring(0, free.name().length()-5);
                long busy = 0;
                for (Transition t : o.transitions()) if (t.name().startsWith("Transmit ") && t.name().endsWith(line)) busy += o.pendingCount(t);
                for (Place p : o.places()) if (p.name().startsWith("Start ") && p.name().endsWith(line)) busy += p.marking();
                check(free.marking() + busy == 1, "Line " + line);
            }
        }
        PetriObject generator = objects.get(0);
        check(generator.place("Generator clock").marking() + generator.pendingCount() == 1, "Generator timer");
        for (PetriObject o : objects) for (Place p : o.places()) check(p.marking() >= 0, "Non-negative markings");
    }
    private static void check(boolean condition, String name) {
        if (!condition) throw new IllegalStateException("Invariant failed: " + name);
    }
}
