package com.example;

import java.util.concurrent.ConcurrentLinkedQueue;

public class LatencyRecorder {
    private final ConcurrentLinkedQueue<Long> latenciesNanos = new ConcurrentLinkedQueue<>();

    public void record(long latencyNanos) {
        latenciesNanos.add(latencyNanos);
    }

    public long[] snapshot() {
        return latenciesNanos.stream().mapToLong(Long::longValue).sorted().toArray();
    }
}