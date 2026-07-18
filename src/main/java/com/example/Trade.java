package com.example;

public class Trade {
    private final long buyOrderId;
    private final long sellOrderId;
    private final long price;
    private final long quantity;

    public Trade(long buyOrderId, long sellOrderId, long price, long quantity) {
        this.buyOrderId = buyOrderId;
        this.sellOrderId = sellOrderId;
        this.price = price;
        this.quantity = quantity;
    }

    public long getBuyOrderId() { return buyOrderId; }
    public long getSellOrderId() { return sellOrderId; }
    public long getPrice() { return price; }
    public long getQuantity() { return quantity; }

    @Override
    public String toString() {
        return "Trade{buy=" + buyOrderId + ", sell=" + sellOrderId +
               ", price=" + price + ", qty=" + quantity + "}";
    }
}