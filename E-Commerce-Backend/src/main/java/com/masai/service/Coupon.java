package com.masai.service;

public enum Coupon {
    SAVE20(20),
    SAVE30(30),
    SAVE50(50);

    private final int discountPercent;

    Coupon(int discountPercent) {
        this.discountPercent = discountPercent;
    }

    public int getDiscountPercent() {
        return discountPercent;
    }
}
