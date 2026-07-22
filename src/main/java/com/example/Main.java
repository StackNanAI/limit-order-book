package com.example;

import java.util.concurrent.atomic.AtomicLong;

public class Main {
    public static void main(String[] args) throws InterruptedException {

        EventLogger logger = new EventLogger("trade_log.txt");
        Thread loggerThread = new Thread(logger);
        loggerThread.start();

        OrderBook book = new OrderBook(logger);
        MatchingEngine engine = new MatchingEngine(book);
        Thread engineThread = new Thread(engine);
        engineThread.start();

        AtomicLong orderIdCounter = new AtomicLong(1);
        OrderGenerator generator = new OrderGenerator(engine, orderIdCounter, 50, 15000); // 50 orders/sec, fair value $150.00
        Thread generatorThread = new Thread(generator);
        generatorThread.start();

        System.out.println("Simulation running... (10 seconds)");

        // Print a live snapshot every second, for 10 seconds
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