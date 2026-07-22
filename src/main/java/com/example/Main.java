package com.example;

public class Main {
    public static void main(String[] args) throws InterruptedException {

        EventLogger logger = new EventLogger("trade_log.txt");
        Thread loggerThread = new Thread(logger);
        loggerThread.start();

        OrderBook book = new OrderBook(logger);

        MatchingEngine engine = new MatchingEngine(book);
        Thread engineThread = new Thread(engine);
        engineThread.start();

        Thread producer1 = new Thread(() -> {
            engine.submitOrder(new Order(1, Order.Side.SELL, 15020, 100, System.nanoTime()));
            engine.submitOrder(new Order(2, Order.Side.SELL, 15020, 50, System.nanoTime()));
        });

        Thread producer2 = new Thread(() -> {
            engine.submitOrder(new Order(3, Order.Side.SELL, 15050, 200, System.nanoTime()));
        });

        Thread producer3 = new Thread(() -> {
            engine.submitOrder(new Order(4, Order.Side.BUY, 15030, 120, System.nanoTime()));
        });

        producer1.start();
        producer2.start();
        producer3.start();

        // Wait for all producers to finish SUBMITTING orders to the queue
        producer1.join();
        producer2.join();
        producer3.join();

        // No sleep needed: shutdown() + join() together guarantee the queue is fully drained
        engine.shutdown();
        engineThread.join(); // blocks until run() actually exits, i.e. queue is empty

        book.printBook();

        logger.shutdown();
        loggerThread.join();
    }
}