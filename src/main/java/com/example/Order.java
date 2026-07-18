package com.example;

public class Order {
    public enum Side { BUY, SELL }

    private final long orderId;
    private final Side side;
    private final long price;
    private long quantity;
    private final long timestamp;
    private boolean cancelled = false;

    public Order(long orderId, Side side, long price, long quantity, long timestamp) {
        this.orderId = orderId;
        this.side = side;
        this.price = price;
        this.quantity = quantity;
        this.timestamp = timestamp;
    }

    public long getOrderId() { return orderId; }
    public Side getSide() { return side; }
    public long getPrice() { return price; }
    public long getQuantity() { return quantity; }
    public long getTimestamp() { return timestamp; }

    public void reduceQuantity(long amount) {
        this.quantity -= amount;
    }

    public boolean isFilled() {
        return quantity <= 0;
    }

    public void cancel() {
        this.cancelled = true;
    }

    public boolean isCancelled() {
        return cancelled;
    }
}