package ua.kpi.hrabenko.b3.statistics;

public final class QueueStatistics {
    private double observedTimeMs;
    private double queueArea;
    private double reserveTimeMs;
    private int maxQueue;

    private final double[] timeByQueueLengthMs;

    public QueueStatistics(int capacity) {
        timeByQueueLengthMs = new double[capacity + 1];
    }

    public void record(double elapsedMs, int queuedPackets, boolean reserveOn) {
        if (!Double.isFinite(elapsedMs) || elapsedMs < 0 || queuedPackets < 0 || queuedPackets >= timeByQueueLengthMs.length)
            throw new IllegalArgumentException("Invalid statistical observation");
        if (elapsedMs == 0) return;

        observedTimeMs += elapsedMs;
        timeByQueueLengthMs[queuedPackets] += elapsedMs;
        queueArea += queuedPackets * elapsedMs;
        maxQueue = Math.max(maxQueue, queuedPackets);

        if (reserveOn) {
            reserveTimeMs += elapsedMs;
        }
    }

    public double meanQueue() {
        return queueArea / observedTimeMs;
    }

    public int maxQueue() {
        return maxQueue;
    }

    public double reserveProbability() {
        return reserveTimeMs / observedTimeMs;
    }

    public double probabilityOfQueueLength(int queueLength) {
        return timeByQueueLengthMs[queueLength] / observedTimeMs;
    }
}