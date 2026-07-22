package com.example;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class OrderGenerator implements Runnable {

    private final MatchingEngine engine;
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicLong orderIdCounter;
    private final int ordersPerSecond;
    private long fairValue; // center price, in cents, e.g. 15000 = $150.00

    // Keep track of recently placed order IDs so we can occasionally cancel one
    private final List<Long> recentOrderIds = new CopyOnWriteArrayList<>();

    public OrderGenerator(MatchingEngine engine, AtomicLong orderIdCounter, int ordersPerSecond, long startingFairValue) {
        this.engine = engine;
        this.orderIdCounter = orderIdCounter;
        this.ordersPerSecond = ordersPerSecond;
        this.fairValue = startingFairValue;
    }

    @Override
    public void run() {
        long delayMillis = 1000 / ordersPerSecond;
        ThreadLocalRandom random = ThreadLocalRandom.current();

        while (running.get()) {
            // Occasionally let the "fair value" drift, like a real market slowly moving
            if (random.nextInt(100) < 5) {
                fairValue += random.nextBoolean() ? 1 : -1;
            }

            // Small chance to cancel a recent order instead of creating a new one
            if (!recentOrderIds.isEmpty() && random.nextInt(100) < 10) {
                long idToCancel = recentOrderIds.remove(random.nextInt(recentOrderIds.size()));
                engine.submitCancel(idToCancel);
            } else {
                long id = orderIdCounter.getAndIncrement();
                Order.Side side = random.nextBoolean() ? Order.Side.BUY : Order.Side.SELL;

                // Prices cluster around fair value using a rough bell-curve-like spread
                long offset = (long) (random.nextGaussian() * 20); // spread of ~20 cents
                long price = fairValue + offset;

                long qty = random.nextInt(1, 200);

                Order order = new Order(id, side, price, qty, System.nanoTime());
                engine.submitOrder(order);

                recentOrderIds.add(id);
                if (recentOrderIds.size() > 200) {
                    recentOrderIds.remove(0); // don't let this grow forever
                }
            }

            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    public void stop() {
        running.set(false);
    }
}