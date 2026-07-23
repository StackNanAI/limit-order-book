package com.example;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.ThreadLocalRandom;

public class Main {
    public static void main(String[] args) throws InterruptedException {

        System.out.println("=== Running latency benchmark ===");
        runBenchmark();
        runSteadyStateBenchmark();

        System.out.println("\n=== Running live simulation ===");
        runLiveSimulation();
    }

    private static void runBenchmark() throws InterruptedException {
        LatencyRecorder latencyRecorder = new LatencyRecorder();
        OrderBook book = new OrderBook(null);
        MatchingEngine engine = new MatchingEngine(book, latencyRecorder);
        Thread engineThread = new Thread(engine);
        engineThread.start();

        int numOrders = 100_000;
        AtomicLong idCounter = new AtomicLong(1);
        ThreadLocalRandom random = ThreadLocalRandom.current();

        long benchmarkStart = System.nanoTime();

        for (int i = 0; i < numOrders; i++) {
            long id = idCounter.getAndIncrement();
            Order.Side side = random.nextBoolean() ? Order.Side.BUY : Order.Side.SELL;
            long price = 15000 + random.nextInt(-50, 51);
            long qty = random.nextInt(1, 200);
            engine.submitOrder(new Order(id, side, price, qty, System.nanoTime()));
        }

        engine.shutdown();
        engineThread.join();

        long benchmarkDurationNanos = System.nanoTime() - benchmarkStart;
        double seconds = benchmarkDurationNanos / 1_000_000_000.0;
        double ordersPerSecond = numOrders / seconds;

        long[] latencies = latencyRecorder.snapshot();
        long p50 = percentile(latencies, 50);
        long p99 = percentile(latencies, 99);
        long p999 = percentile(latencies, 99.9);

        System.out.println("Orders processed: " + numOrders);
        System.out.println("Duration: " + String.format("%.3f", seconds) + "s");
        System.out.println("Throughput: " + String.format("%.0f", ordersPerSecond) + " orders/sec");
        System.out.println("Latency p50: " + (p50 / 1000) + " microseconds");
        System.out.println("Latency p99: " + (p99 / 1000) + " microseconds");
        System.out.println("Latency p99.9: " + (p999 / 1000) + " microseconds");
    }


    private static void runSteadyStateBenchmark() throws InterruptedException {
        LatencyRecorder latencyRecorder = new LatencyRecorder();
        OrderBook book = new OrderBook(null);
        MatchingEngine engine = new MatchingEngine(book, latencyRecorder);
        Thread engineThread = new Thread(engine);
        engineThread.start();

        int numOrders = 20_000;
        AtomicLong idCounter = new AtomicLong(1);
        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (int i = 0; i < numOrders; i++) {
            long id = idCounter.getAndIncrement();
            Order.Side side = random.nextBoolean() ? Order.Side.BUY : Order.Side.SELL;
            long price = 15000 + random.nextInt(-50, 51);
            long qty = random.nextInt(1, 200);
            engine.submitOrder(new Order(id, side, price, qty, System.nanoTime()));

            // Pace submissions so the queue never really backs up - simulates sustainable load
            Thread.sleep(0, 50_000); // ~0.05ms between orders -> ~20,000 orders/sec arrival rate
        }

        engine.shutdown();
        engineThread.join();

        long[] latencies = latencyRecorder.snapshot();
        System.out.println("\n--- Steady-state latency (queue kept shallow) ---");
        System.out.println("Latency p50: " + (percentile(latencies, 50) / 1000.0) + " microseconds");
        System.out.println("Latency p99: " + (percentile(latencies, 99) / 1000.0) + " microseconds");
        System.out.println("Latency p99.9: " + (percentile(latencies, 99.9) / 1000.0) + " microseconds");
    }

    private static long percentile(long[] sortedLatencies, double percentile) {
        if (sortedLatencies.length == 0) return 0;
        int index = (int) Math.ceil(percentile / 100.0 * sortedLatencies.length) - 1;
        index = Math.max(0, Math.min(index, sortedLatencies.length - 1));
        return sortedLatencies[index];
    }

    private static void runLiveSimulation() throws InterruptedException {
        EventLogger logger = new EventLogger("trade_log.txt");
        Thread loggerThread = new Thread(logger);
        loggerThread.start();

        OrderBook book = new OrderBook(logger);
        MatchingEngine engine = new MatchingEngine(book, null); // no latency tracking needed here
        Thread engineThread = new Thread(engine);
        engineThread.start();

        AtomicLong orderIdCounter = new AtomicLong(1);
        OrderGenerator generator = new OrderGenerator(engine, orderIdCounter, 50, 15000);
        Thread generatorThread = new Thread(generator);
        generatorThread.start();

        System.out.println("Simulation running... (10 seconds)");

        for (int second = 1; second <= 10; second++) {
            Thread.sleep(1000);
            System.out.println("\n--- t=" + second + "s ---");
            System.out.println("Best bid: " + book.getBestBid() + " | Best ask: " + book.getBestAsk());
            System.out.println("Total trades so far: " + book.getAllTrades().size());
        }

        System.out.println("\nStopping simulation...");
        generator.stop();
        generatorThread.join();

        engine.shutdown();
        engineThread.join();

        System.out.println("\nFinal book state:");
        book.printBook();
        System.out.println("Total trades executed: " + book.getAllTrades().size());

        logger.shutdown();
        loggerThread.join();
    }
}