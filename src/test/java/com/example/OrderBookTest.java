package com.example;

import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class OrderBookTest {

    @Test
    void restingOrderStaysOnBookWhenNoMatch() {
        OrderBook book = new OrderBook(null);
        List<Trade> trades = book.addOrder(new Order(1, Order.Side.SELL, 15000, 100, System.nanoTime()));
        assertEquals(0, trades.size(), "No trades should occur when book is empty");
    }

    @Test
    void buyOrderMatchesRestingSellOrder() {
        OrderBook book = new OrderBook(null);
        book.addOrder(new Order(1, Order.Side.SELL, 15000, 100, System.nanoTime()));
        List<Trade> trades = book.addOrder(new Order(2, Order.Side.BUY, 15000, 100, System.nanoTime()));
        assertEquals(1, trades.size(), "Exactly one trade should occur");
        assertEquals(100, trades.get(0).getQuantity(), "Trade quantity should match fully");
    }

    @Test
    void partialFillLeavesRemainderOnBook() {
        OrderBook book = new OrderBook(null);
        book.addOrder(new Order(1, Order.Side.SELL, 15000, 100, System.nanoTime()));
        List<Trade> trades = book.addOrder(new Order(2, Order.Side.BUY, 15000, 40, System.nanoTime()));
        assertEquals(1, trades.size());
        assertEquals(40, trades.get(0).getQuantity(), "Only 40 shares should trade");
    }

    @Test
    void cancelledOrderCannotBeCancelledTwice() {
        OrderBook book = new OrderBook(null);
        book.addOrder(new Order(1, Order.Side.SELL, 15000, 100, System.nanoTime()));
        assertTrue(book.cancelOrder(1), "First cancel should succeed");
        assertFalse(book.cancelOrder(1), "Second cancel should fail, already cancelled");
    }

    @Test
    void priceTimePriorityRespectsOrderOfArrival() {
        OrderBook book = new OrderBook(null);
        book.addOrder(new Order(1, Order.Side.SELL, 15000, 60, System.nanoTime()));
        book.addOrder(new Order(2, Order.Side.SELL, 15000, 60, System.nanoTime()));
        List<Trade> trades = book.addOrder(new Order(3, Order.Side.BUY, 15000, 80, System.nanoTime()));

        assertEquals(2, trades.size(), "Should match against both resting orders");
        assertEquals(1, trades.get(0).getSellOrderId(), "Order 1 (arrived first) must be matched first");
        assertEquals(60, trades.get(0).getQuantity(), "Order 1 should be fully filled");
        assertEquals(2, trades.get(1).getSellOrderId(), "Order 2 (arrived second) matched next");
        assertEquals(20, trades.get(1).getQuantity(), "Order 2 should only be partially filled (80-60=20)");
    }

    @Test
    void nonCrossingOrderRestsWithoutTrading() {
        OrderBook book = new OrderBook(null);
        book.addOrder(new Order(1, Order.Side.SELL, 15000, 100, System.nanoTime()));
        List<Trade> trades = book.addOrder(new Order(2, Order.Side.BUY, 14990, 50, System.nanoTime()));
        assertEquals(0, trades.size(), "No trade should occur since buy price is below best ask");
    }
}