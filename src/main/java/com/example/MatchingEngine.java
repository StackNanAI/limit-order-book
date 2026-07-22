package com.example;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class MatchingEngine implements Runnable {

    private final BlockingQueue<Order> incomingOrders = new LinkedBlockingQueue<>();
    private final OrderBook orderBook;
    private volatile boolean running = true;

    public MatchingEngine(OrderBook orderBook) {
        this.orderBook = orderBook;
    }

    // Called by ANY producer thread - thread-safe, never blocks (unbounded queue)
    public void submitOrder(Order order) {
        incomingOrders.offer(order);
    }

    // Runs on ONE dedicated thread - this is the only thread that ever touches orderBook
    @Override
    public void run() {
        while (running || !incomingOrders.isEmpty()) {
            Order order = incomingOrders.poll();
            if (order != null) {
                orderBook.addOrder(order);
            } else {
                try {
                    Thread.sleep(1); // avoid busy-waiting when queue is empty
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