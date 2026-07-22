package com.example;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class OrderBook {

    private final TreeMap<Long, LinkedList<Order>> bids = new TreeMap<>(Comparator.reverseOrder());
    private final TreeMap<Long, LinkedList<Order>> asks = new TreeMap<>();
    private final List<Trade> trades = new ArrayList<>();
    private final Map<Long, Order> orderIndex = new HashMap<>();
    private final EventLogger logger; // NEW

    public OrderBook(EventLogger logger) {
        this.logger = logger;
    }

    public List<Trade> addOrder(Order incoming) {
        List<Trade> newTrades = new ArrayList<>();

        if (logger != null) {
            logger.log(new OrderEvent(OrderEvent.Type.NEW_ORDER, System.nanoTime(),
                "id=" + incoming.getOrderId() + " side=" + incoming.getSide() +
                " price=" + incoming.getPrice() + " qty=" + incoming.getQuantity()));
        }

        if (incoming.getSide() == Order.Side.BUY) {
            matchBuyOrder(incoming, newTrades);
            if (!incoming.isFilled()) {
                restOrder(incoming, bids);
            }
        } else {
            matchSellOrder(incoming, newTrades);
            if (!incoming.isFilled()) {
                restOrder(incoming, asks);
            }
        }

        for (Trade t : newTrades) {
            if (logger != null) {
                logger.log(new OrderEvent(OrderEvent.Type.TRADE, System.nanoTime(), t.toString()));
            }
        }

        trades.addAll(newTrades);
        return newTrades;
    }

    public boolean cancelOrder(long orderId) {
        Order order = orderIndex.get(orderId);
        if (order == null || order.isCancelled() || order.isFilled()) {
            return false;
        }

        TreeMap<Long, LinkedList<Order>> book = (order.getSide() == Order.Side.BUY) ? bids : asks;
        LinkedList<Order> ordersAtPrice = book.get(order.getPrice());

        if (ordersAtPrice != null) {
            ordersAtPrice.remove(order);
            if (ordersAtPrice.isEmpty()) {
                book.remove(order.getPrice());
            }
        }

        order.cancel();
        orderIndex.remove(orderId);

        if (logger != null) {
            logger.log(new OrderEvent(OrderEvent.Type.CANCEL, System.nanoTime(), "id=" + orderId));
        }

        return true;
    }

    private void matchBuyOrder(Order incoming, List<Trade> newTrades) {
        while (!incoming.isFilled() && !asks.isEmpty()) {
            Map.Entry<Long, LinkedList<Order>> bestAskEntry = asks.firstEntry();
            long bestAskPrice = bestAskEntry.getKey();

            if (incoming.getPrice() < bestAskPrice) {
                break;
            }

            LinkedList<Order> ordersAtPrice = bestAskEntry.getValue();
            Order resting = ordersAtPrice.peekFirst();

            long tradeQty = Math.min(incoming.getQuantity(), resting.getQuantity());

            newTrades.add(new Trade(incoming.getOrderId(), resting.getOrderId(), bestAskPrice, tradeQty));

            incoming.reduceQuantity(tradeQty);
            resting.reduceQuantity(tradeQty);

            if (resting.isFilled()) {
                ordersAtPrice.pollFirst();
                orderIndex.remove(resting.getOrderId()); // NEW: clean up index on fill
                if (ordersAtPrice.isEmpty()) {
                    asks.remove(bestAskPrice);
                }
            }
        }
    }

    private void matchSellOrder(Order incoming, List<Trade> newTrades) {
        while (!incoming.isFilled() && !bids.isEmpty()) {
            Map.Entry<Long, LinkedList<Order>> bestBidEntry = bids.firstEntry();
            long bestBidPrice = bestBidEntry.getKey();

            if (incoming.getPrice() > bestBidPrice) {
                break;
            }

            LinkedList<Order> ordersAtPrice = bestBidEntry.getValue();
            Order resting = ordersAtPrice.peekFirst();

            long tradeQty = Math.min(incoming.getQuantity(), resting.getQuantity());

            newTrades.add(new Trade(resting.getOrderId(), incoming.getOrderId(), bestBidPrice, tradeQty));

            incoming.reduceQuantity(tradeQty);
            resting.reduceQuantity(tradeQty);

            if (resting.isFilled()) {
                ordersAtPrice.pollFirst();
                orderIndex.remove(resting.getOrderId()); // NEW
                if (ordersAtPrice.isEmpty()) {
                    bids.remove(bestBidPrice);
                }
            }
        }
    }

    private void restOrder(Order order, TreeMap<Long, LinkedList<Order>> book) {
        book.computeIfAbsent(order.getPrice(), p -> new LinkedList<>()).addLast(order);
        orderIndex.put(order.getOrderId(), order); // NEW: register in index when it starts resting
    }

    public void printBook() {
        System.out.println("---- ASKS (sell side) ----");
        for (Map.Entry<Long, LinkedList<Order>> entry : asks.entrySet()) {
            System.out.println("Price: " + entry.getKey() + " | Orders: " + entry.getValue().size());
        }
        System.out.println("---- BIDS (buy side) ----");
        for (Map.Entry<Long, LinkedList<Order>> entry : bids.entrySet()) {
            System.out.println("Price: " + entry.getKey() + " | Orders: " + entry.getValue().size());
        }
    }

    public List<Trade> getAllTrades() {
        return new ArrayList<>(trades);
    }

    public long getTotalBidQuantity() {
        long total = 0;
        for (LinkedList<Order> level : bids.values()) {
            for (Order o : level) {
                total += o.getQuantity();
            }
        }
        return total;
    }

    public long getTotalAskQuantity() {
        long total = 0;
        for (LinkedList<Order> level : asks.values()) {
            for (Order o : level) {
                total += o.getQuantity();
            }
        }
        return total;
    }

    public Long getBestBid() {
        return bids.isEmpty() ? null : bids.firstKey();
    }

    public Long getBestAsk() {
        return asks.isEmpty() ? null : asks.firstKey();
    }
}