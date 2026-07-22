package com.example;

public class EngineCommand {
    public enum Type { NEW_ORDER, CANCEL }

    private final Type type;
    private final Order order;      // populated if type == NEW_ORDER
    private final long cancelOrderId; // populated if type == CANCEL

    private EngineCommand(Type type, Order order, long cancelOrderId) {
        this.type = type;
        this.order = order;
        this.cancelOrderId = cancelOrderId;
    }

    public static EngineCommand newOrder(Order order) {
        return new EngineCommand(Type.NEW_ORDER, order, -1);
    }

    public static EngineCommand cancel(long orderId) {
        return new EngineCommand(Type.CANCEL, null, orderId);
    }

    public Type getType() { return type; }
    public Order getOrder() { return order; }
    public long getCancelOrderId() { return cancelOrderId; }
}