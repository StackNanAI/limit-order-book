package com.example;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class MatchingEngine implements Runnable {

    private final BlockingQueue<EngineCommand> incomingCommands = new LinkedBlockingQueue<>();
    private final OrderBook orderBook;
    private volatile boolean running = true;

    public MatchingEngine(OrderBook orderBook) {
        this.orderBook = orderBook;
    }

    public void submitOrder(Order order) {
        incomingCommands.offer(EngineCommand.newOrder(order));
    }

    public void submitCancel(long orderId) {
        incomingCommands.offer(EngineCommand.cancel(orderId));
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