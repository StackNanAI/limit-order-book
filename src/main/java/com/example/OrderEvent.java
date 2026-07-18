package com.example;

public class OrderEvent {
    public enum Type { NEW_ORDER, TRADE, CANCEL }

    private final Type type;
    private final long timestamp;
    private final String details;

    public OrderEvent(Type type, long timestamp, String details) {
        this.type = type;
        this.timestamp = timestamp;
        this.details = details;
    }

    public Type getType() { return type; }
    public long getTimestamp() { return timestamp; }
    public String getDetails() { return details; }

    @Override
    public String toString() {
        return timestamp + " | " + type + " | " + details;
    }
}