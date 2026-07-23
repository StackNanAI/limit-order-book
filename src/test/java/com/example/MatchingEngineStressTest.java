package com.example;

import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;

public class MatchingEngineStressTest {

    @Test
    void concurrentOrderSubmissionPreservesInvariants() throws InterruptedException {
        OrderBook book = new OrderBook(null); // no logger needed for this test
        MatchingEngine engine = new MatchingEngine(book, null);
        Thread engineThread = new Thread(engine);
        engineThread.start();

        int numProducers = 4;
        int ordersPerProducer = 2500;

        AtomicLong totalBuyQtySubmitted = new AtomicLong(0);
        AtomicLong totalSellQtySubmitted = new AtomicLong(0);
        AtomicLong orderIdCounter = new AtomicLong(1);

        Thread[] producers = new Thread[numProducers];

        for (int p = 0; p < numProducers; p++) {
            producers[p] = new Thread(() -> {
                ThreadLocalRandom random = ThreadLocalRandom.current();
                for (int i = 0; i < ordersPerProducer; i++) {
                    long id = orderIdCounter.getAndIncrement();
                    Order.Side side = random.nextBoolean() ? Order.Side.BUY : Order.Side.SELL;
                    long price = 15000 + random.nextInt(-50, 51); // prices cluster around 150.00
                    long qty = random.nextInt(1, 100);

                    if (side == Order.Side.BUY) {
                        totalBuyQtySubmitted.addAndGet(qty);
                    } else {
                        totalSellQtySubmitted.addAndGet(qty);
                    }

                    engine.submitOrder(new Order(id, side, price, qty, System.nanoTime()));
                }
            });
        }

        for (Thread producer : producers) producer.start();
        for (Thread producer : producers) producer.join(); // wait for all submissions to finish

        engine.shutdown();
        engineThread.join(); // guarantees the queue is FULLY drained before we inspect anything

        long restingBuyQty = book.getTotalBidQuantity();
        long restingSellQty = book.getTotalAskQuantity();

        long totalTradedQty = 0;
        for (Trade t : book.getAllTrades()) {
            totalTradedQty += t.getQuantity();
        }

        // Invariant 1: every unit of submitted quantity is either traded or still resting - nothing lost, nothing duplicated
        assertEquals(totalTradedQty, totalBuyQtySubmitted.get() - restingBuyQty,
            "All submitted BUY quantity must be accounted for as either traded or resting");
        assertEquals(totalTradedQty, totalSellQtySubmitted.get() - restingSellQty,
            "All submitted SELL quantity must be accounted for as either traded or resting");

        // Invariant 2: nothing should ever end up negative
        assertTrue(restingBuyQty >= 0, "Resting buy quantity cannot be negative");
        assertTrue(restingSellQty >= 0, "Resting sell quantity cannot be negative");

        // Invariant 3: the book must never be left in a "crossed" state (best bid >= best ask)
        Long bestBid = book.getBestBid();
        Long bestAsk = book.getBestAsk();
        if (bestBid != null && bestAsk != null) {
            assertTrue(bestBid < bestAsk,
                "Book must not be crossed: best bid (" + bestBid + ") should be less than best ask (" + bestAsk + ")");
        }

        System.out.println("--- Stress test summary ---");
        System.out.println("Total orders submitted: " + (numProducers * ordersPerProducer));
        System.out.println("Total trades executed: " + book.getAllTrades().size());
        System.out.println("Total BUY qty submitted: " + totalBuyQtySubmitted.get());
        System.out.println("Total SELL qty submitted: " + totalSellQtySubmitted.get());
        System.out.println("Resting BUY qty: " + restingBuyQty);
        System.out.println("Resting SELL qty: " + restingSellQty);
        System.out.println("Total traded qty: " + totalTradedQty);
    }
}