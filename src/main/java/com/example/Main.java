package com.example;

import java.util.List;

public class Main {
    public static void main(String[] args) throws InterruptedException {

        EventLogger logger = new EventLogger("trade_log.txt");
        Thread loggerThread = new Thread(logger);
        loggerThread.start();

        OrderBook book = new OrderBook(logger);

        book.addOrder(new Order(1, Order.Side.SELL, 15020, 100, System.nanoTime()));
        book.addOrder(new Order(2, Order.Side.SELL, 15020, 50, System.nanoTime()));
        book.addOrder(new Order(3, Order.Side.SELL, 15050, 200, System.nanoTime()));

        book.printBook();

        System.out.println("\nIncoming: BUY 120 @ 15030\n");
        List<Trade> trades = book.addOrder(new Order(4, Order.Side.BUY, 15030, 120, System.nanoTime()));
        for (Trade t : trades) {
            System.out.println(t);
        }

        book.printBook();

        System.out.println("\n--- Cancel test ---");
        book.addOrder(new Order(6, Order.Side.SELL, 15080, 75, System.nanoTime()));
        book.printBook();

        System.out.println("\nCancelling order 6...");
        boolean result = book.cancelOrder(6);
        System.out.println("Cancel successful: " + result);
        book.printBook();

        System.out.println("\nTrying to cancel order 6 again...");
        boolean result2 = book.cancelOrder(6);
        System.out.println("Cancel successful: " + result2);

        // Give the logger a moment to catch up before shutting down
        Thread.sleep(200);
        logger.shutdown();
        loggerThread.join();
    }
}