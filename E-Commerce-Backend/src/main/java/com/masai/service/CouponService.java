package com.masai.service;
import com.masai.service.Coupon;
import org.springframework.stereotype.Service;
@Service
public class CouponService {
    
    public double applyCoupon(double totalAmount, Coupon coupon) {
        double discount = (coupon.getDiscountPercent() / 100.0) * totalAmount;
        return totalAmount - discount;
    }
}
