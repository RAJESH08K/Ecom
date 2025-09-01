package com.masai.service;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.masai.exception.CartItemNotFound;
import com.masai.exception.CustomerNotFoundException;
import com.masai.exception.LoginException;
import com.masai.models.Cart;
import com.masai.models.CartDTO;
import com.masai.models.CartItem;
import com.masai.models.Customer;
import com.masai.models.UserSession;
import com.masai.repository.CartDao;
import com.masai.repository.CustomerDao;
import com.masai.repository.ProductDao;
import com.masai.repository.SessionDao;



@Service
public class CartServiceImpl implements CartService {

    @Autowired
    private CouponService couponService;

	@Autowired
	private CartDao cartDao;
	
	@Autowired
	private SessionDao sessionDao;
	
	@Autowired
	private CartItemService cartItemService;
	
	
	@Autowired
	private CustomerDao customerDao;
	
	@Autowired
	private LoginLogoutService loginService;
	
	
	@Autowired
	private ProductDao productDao;
    @Autowired
    private JwtServices jwtServices;

    public double calculateCartWithCoupon(double totalAmount, String couponCode) {
        try {
            Coupon coupon = Coupon.valueOf(couponCode.toUpperCase());
            return couponService.applyCoupon(totalAmount, coupon);
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid coupon code!");
        }
    }

	@Override
	public Cart addProductToCart(CartDTO cartDto, String token) {

                // 🔹 Step 1: Extract username (email/mobile) from JWT
                String username = jwtServices.extractUsername(token);

                // 🔹 Step 2: Fetch Customer by username
                Optional<Customer> opt = customerDao.findByEmailId(username);
                // OR findByMobile(username) depending on what you store in JWT

                if (opt.isEmpty())
                    throw new CustomerNotFoundException("Customer does not exist");

                Customer existingCustomer = opt.get();

                Cart customerCart = existingCustomer.getCustomerCart();
                if (customerCart == null) {
                    customerCart = new Cart();
                    customerCart.setCustomer(existingCustomer);
                }

                List<CartItem> cartItems = customerCart.getCartItems();
                if (cartItems == null) {
                    cartItems = new ArrayList<>();
                    customerCart.setCartItems(cartItems);
                }

                // 🔹 Step 3: Create a cart item
                CartItem item = cartItemService.createItemforCart(cartDto);

                if (cartItems.isEmpty()) {
                    cartItems.add(item);
                    customerCart.setCartTotal(item.getCartProduct().getPrice());
                } else {
                    boolean flag = false;
                    for (CartItem c : cartItems) {
                        if (c.getCartProduct().getProductId().equals(cartDto.getProductId())) {
                            c.setCartItemQuantity(c.getCartItemQuantity() + 1);
                            customerCart.setCartTotal(customerCart.getCartTotal() + c.getCartProduct().getPrice());
                            flag = true;
                            break;
                        }
                    }
                    if (!flag) {
                        cartItems.add(item);
                        customerCart.setCartTotal(customerCart.getCartTotal() + item.getCartProduct().getPrice());
                    }
                }

                // 🔹 Step 4: Save and return
                return cartDao.save(customerCart);
            }






    @Override
    public Cart getCartProduct(String token) {
        System.out.println("Inside get cart");

        // 🔹 Step 1: Strip Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // 🔹 Step 2: Extract username from JWT

        String username = jwtServices.extractUsername(token);

        // 🔹 Step 3: Fetch Customer by username
        Optional<Customer> opt = customerDao.findByEmailId(username); // or findByMobile(username) if JWT stores mobile

        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer existingCustomer = opt.get();

        // 🔹 Step 4: Fetch Customer's Cart
        Cart customerCart = existingCustomer.getCustomerCart();
        if (customerCart == null || customerCart.getCartId() == null) {
            throw new CartItemNotFound("Cart not found for customer");
        }

        Optional<Cart> optCart = cartDao.findById(customerCart.getCartId());
        if (optCart.isEmpty()) {
            throw new CartItemNotFound("Cart not found by ID");
        }

        return optCart.get();
    }




    @Override
    public Cart removeProductFromCart(CartDTO cartDto, String token) {
        // 🔹 Step 1: Strip Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // 🔹 Step 2: Extract username from JWT
        String username = jwtServices.extractUsername(token);

        // 🔹 Step 3: Fetch Customer by username
        Optional<Customer> opt = customerDao.findByEmailId(username); // or findByMobile(username) depending on your JWT

        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer existingCustomer = opt.get();

        // 🔹 Step 4: Get Customer's Cart
        Cart customerCart = existingCustomer.getCustomerCart();
        if (customerCart == null || customerCart.getCartItems() == null || customerCart.getCartItems().isEmpty()) {
            throw new CartItemNotFound("Cart is empty");
        }

        List<CartItem> cartItems = customerCart.getCartItems();
        boolean flag = false;

        // 🔹 Step 5: Remove or decrement product
        Iterator<CartItem> iterator = cartItems.iterator();
        while (iterator.hasNext()) {
            CartItem c = iterator.next();
            if (c.getCartProduct().getProductId().equals(cartDto.getProductId())) {
                c.setCartItemQuantity(c.getCartItemQuantity() - 1);
                customerCart.setCartTotal(customerCart.getCartTotal() - c.getCartProduct().getPrice());

                if (c.getCartItemQuantity() <= 0) {
                    iterator.remove(); // safe removal while iterating
                }

                flag = true;
                break;
            }
        }

        if (!flag) {
            throw new CartItemNotFound("Product not added to cart");
        }

        // 🔹 Step 6: Save updated cart
        Cart updatedCart = cartDao.save(customerCart);

        if (updatedCart.getCartItems().isEmpty()) {
            throw new CartItemNotFound("Cart is empty now");
        }

        return updatedCart;
    }



    // Method to clear entire cart

    @Override
    public Cart clearCart(String token) {
        // 🔹 Step 1: Strip Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // 🔹 Step 2: Extract username from JWT
        String username = jwtServices.extractUsername(token);

        // 🔹 Step 3: Fetch Customer by username
        Optional<Customer> opt = customerDao.findByEmailId(username); // or findByMobile(username) if JWT stores mobile

        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer existingCustomer = opt.get();

        // 🔹 Step 4: Get Customer's Cart
        Cart customerCart = existingCustomer.getCustomerCart();
        if (customerCart == null || customerCart.getCartItems() == null || customerCart.getCartItems().isEmpty()) {
            throw new CartItemNotFound("Cart already empty");
        }

        // 🔹 Step 5: Clear Cart
        customerCart.getCartItems().clear();
        customerCart.setCartTotal(0.0);

        // 🔹 Step 6: Save updated cart
        return cartDao.save(customerCart);
    }

}
