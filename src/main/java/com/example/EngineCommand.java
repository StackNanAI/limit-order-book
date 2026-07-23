package com.example;

public class EngineCommand {
    public enum Type { NEW_ORDER, CANCEL }

    private final Type type;
    private final Order order;
    private final long cancelOrderId;
    private final long submittedAtNanos;

    private EngineCommand(Type type, Order order, long cancelOrderId, long submittedAtNanos) {
        this.type = type;
        this.order = order;
        this.cancelOrderId = cancelOrderId;
        this.submittedAtNanos = submittedAtNanos;
    }

    public static EngineCommand newOrder(Order order, long submittedAtNanos) {
        return new EngineCommand(Type.NEW_ORDER, order, -1, submittedAtNanos);
    }

    public static EngineCommand cancel(long orderId, long submittedAtNanos) {
        return new EngineCommand(Type.CANCEL, null, orderId, submittedAtNanos);
    }

    public Type getType() { return type; }
    public Order getOrder() { return order; }
    public long getCancelOrderId() { return cancelOrderId; }
    public long getSubmittedAtNanos() { return submittedAtNanos; }
}