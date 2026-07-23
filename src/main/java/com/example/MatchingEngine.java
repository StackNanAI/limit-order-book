package com.example;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class MatchingEngine implements Runnable {

    private final BlockingQueue<EngineCommand> incomingCommands = new LinkedBlockingQueue<>();
    private final OrderBook orderBook;
    private volatile boolean running = true;
    private final LatencyRecorder latencyRecorder;

    public MatchingEngine(OrderBook orderBook, LatencyRecorder latencyRecorder) {
        this.orderBook = orderBook;
        this.latencyRecorder = latencyRecorder;
    }

    public void submitOrder(Order order) {
        incomingCommands.offer(EngineCommand.newOrder(order, System.nanoTime()));
    }

    public void submitCancel(long orderId) {
        incomingCommands.offer(EngineCommand.cancel(orderId, System.nanoTime()));
    }

    @Override
    public void run() {
        while (running || !incomingCommands.isEmpty()) {
            EngineCommand command = incomingCommands.poll();
            if (command != null) {
                if (command.getType() == EngineCommand.Type.NEW_ORDER) {
                    orderBook.addOrder(command.getOrder());
                } else {
                    orderBook.cancelOrder(command.getCancelOrderId());
                }
                long latency = System.nanoTime() - command.getSubmittedAtNanos();
                if (latencyRecorder != null) {
                    latencyRecorder.record(latency);
                }
            } else {
                try {
                    Thread.sleep(1);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    public void shutdown() {
        running = false;
    }
}