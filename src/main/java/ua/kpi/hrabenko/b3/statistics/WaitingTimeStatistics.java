package ua.kpi.hrabenko.b3.statistics;

import java.util.ArrayDeque;
import java.util.Deque;

import ua.kpi.hrabenko.b3.petri.Place;
import ua.kpi.hrabenko.b3.petri.Transition;

public final class WaitingTimeStatistics {
    private final Place queueBC1;
    private final Place queueBC2;
    private final double observationStartMs;

    private final Deque<Double> enteredBC1 = new ArrayDeque<>();
    private final Deque<Double> enteredBC2 = new ArrayDeque<>();

    private double sumTransmissionStartsMs;
    private double sumQueueEntriesMs;
    private int measuredPackets;

    public WaitingTimeStatistics(
            Place queueBC1, Place queueBC2, double observationStartMs
    ) {
        this.queueBC1 = queueBC1;
        this.queueBC2 = queueBC2;
        this.observationStartMs = observationStartMs;
    }

    public void onTransitionStart(Transition transition, double timeMs) {
        for (var input : transition.inputs()) {
            if (input.place() == queueBC1) {
                recordDeparture(enteredBC1, timeMs);
            } else if (input.place() == queueBC2) {
                recordDeparture(enteredBC2, timeMs);
            }
        }

        for (var output : transition.outputs()) {
            if (output.place() == queueBC1) {
                enteredBC1.addLast(timeMs);
            } else if (output.place() == queueBC2) {
                enteredBC2.addLast(timeMs);
            }
        }
    }

    private void recordDeparture(Deque<Double> entryTimes, double timeMs) {
        double enteredAt = entryTimes.removeFirst();
        if (enteredAt >= observationStartMs) {
            sumTransmissionStartsMs += timeMs;
            sumQueueEntriesMs += enteredAt;
            measuredPackets++;
        }
    }

    public int measuredPackets() {
        return measuredPackets;
    }

    public double meanWaitMs() {
        return (sumTransmissionStartsMs - sumQueueEntriesMs) / measuredPackets;
    }
}
