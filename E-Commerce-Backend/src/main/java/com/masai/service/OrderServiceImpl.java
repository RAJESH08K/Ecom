package com.masai.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import com.masai.Config.JwtTokenProvider;
import com.masai.exception.CustomerNotFoundException;
import com.masai.repository.CustomerDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.masai.exception.LoginException;
import com.masai.exception.OrderException;
import com.masai.models.CartDTO;
import com.masai.models.CartItem;
import com.masai.models.Customer;
import com.masai.models.Order;
import com.masai.models.OrderDTO;
import com.masai.models.OrderStatusValues;
import com.masai.models.ProductStatus;
import com.masai.repository.OrderDao;

@Service
public class OrderServiceImpl implements OrderService {
	@Autowired
	private OrderDao oDao;
	
	@Autowired
	private CustomerService cs;

    @Autowired
    private CustomerDao customerDao;
	
	@Autowired
	private CartServiceImpl cartservicei;

    @Autowired
    private JwtServices jwtServices;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private CouponService couponService;

    public double placeOrder(double totalAmount, String couponCode) {
        try {
            Coupon coupon = Coupon.valueOf(couponCode.toUpperCase());
            double finalAmount = couponService.applyCoupon(totalAmount, coupon);

            return finalAmount;
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid coupon code!");
        }
    }

    @Override
    public Order saveOrder(OrderDTO odto, String token) throws LoginException, OrderException {
        //  Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        //  Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token. Kindly login again.");
        }

        // Extract username (email or mobile) from JWT
        String username = jwtServices.extractUsername(token);

        // Fetch logged-in customer
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            opt = customerDao.findByMobileNo(username);
        }

        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer loggedInCustomer = opt.get();

        // Prepare new order
        Order newOrder = new Order();
        newOrder.setCustomer(loggedInCustomer);

        // Get card details
        String usersCardNumber = loggedInCustomer.getCreditCard().getCardNumber();
        String userGivenCardNumber = odto.getCardNumber().getCardNumber();

        // Get cart details
        List<CartItem> productsInCart = loggedInCustomer.getCustomerCart().getCartItems();
        List<CartItem> productsInOrder = new ArrayList<>(productsInCart);

        newOrder.setOrdercartItems(productsInOrder);
        newOrder.setTotal(loggedInCustomer.getCustomerCart().getCartTotal());

        //  Validate cart is not empty
        if (productsInCart.isEmpty()) {
            throw new OrderException("No products in Cart");
        }

        // Validate card details (if correct → SUCCESS else PENDING)
        boolean cardValid = usersCardNumber.equals(userGivenCardNumber)
                && odto.getCardNumber().getCardValidity().equals(loggedInCustomer.getCreditCard().getCardValidity())
                && odto.getCardNumber().getCardCVV().equals(loggedInCustomer.getCreditCard().getCardCVV());

        if (cardValid) {
            newOrder.setCardNumber(userGivenCardNumber);
            newOrder.setAddress(loggedInCustomer.getAddress().get(odto.getAddressType()));
            newOrder.setDate(LocalDate.now());
            newOrder.setOrderStatus(OrderStatusValues.SUCCESS);

            // Deduct inventory quantities
            for (CartItem cartItem : productsInCart) {
                Integer remainingQuantity = cartItem.getCartProduct().getQuantity() - cartItem.getCartItemQuantity();
                if (remainingQuantity < 0 || cartItem.getCartProduct().getStatus() == ProductStatus.OUTOFSTOCK) {
                    CartDTO cartdto = new CartDTO();
                    cartdto.setProductId(cartItem.getCartProduct().getProductId());
                    cartservicei.removeProductFromCart(cartdto, token);
                    throw new OrderException("Product " + cartItem.getCartProduct().getProductName() + " OUT OF STOCK");
                }
                cartItem.getCartProduct().setQuantity(remainingQuantity);
                if (remainingQuantity == 0) {
                    cartItem.getCartProduct().setStatus(ProductStatus.OUTOFSTOCK);
                }
            }
        } else {
            // Invalid card → mark as pending
            newOrder.setCardNumber(null);
            newOrder.setAddress(loggedInCustomer.getAddress().get(odto.getAddressType()));
            newOrder.setDate(LocalDate.now());
            newOrder.setOrderStatus(OrderStatusValues.PENDING);
        }

        // Clear the cart after order creation
        cartservicei.clearCart(token);

        return oDao.save(newOrder);
    }

    @Override
    public Order getOrderByOrderId(Integer orderId, String token)
            throws OrderException, LoginException, CustomerNotFoundException {

        //  Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token. Kindly login again.");
        }

        //  Extract username from token
        String username = jwtServices.extractUsername(token);

        // Fetch logged-in customer (via email or mobile)
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            opt = customerDao.findByMobileNo(username);
        }
        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer loggedInCustomer = opt.get();

        // Fetch order and ensure it belongs to the logged-in customer
        Order order = oDao.findById(orderId)
                .orElseThrow(() -> new OrderException("No order exists with given OrderId " + orderId));

        if (!order.getCustomer().getCustomerId().equals(loggedInCustomer.getCustomerId())) {
            throw new OrderException("You are not authorized to view this order");
        }

        return order;
    }


    @Override
    public List<Order> getAllOrders(String token)
            throws OrderException, LoginException, CustomerNotFoundException {

        // Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token. Kindly login again.");
        }

        //  Extract username from token
        String username = jwtServices.extractUsername(token);

        // Fetch logged-in customer (via email or mobile)
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            opt = customerDao.findByMobileNo(username);
        }
        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer loggedInCustomer = opt.get();

        //  Fetch only this customer's orders
        List<Order> myOrders = loggedInCustomer.getOrders();

        if (myOrders == null || myOrders.isEmpty()) {
            throw new OrderException("No orders exist for your account");
        }

        return myOrders;
    }

    @Override
    public Order cancelOrderByOrderId(Integer orderId, String token)
            throws OrderException, LoginException, CustomerNotFoundException {

        // Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token. Kindly login again.");
        }

        //  Extract username from token
        String username = jwtServices.extractUsername(token);

        // Fetch logged-in customer
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            opt = customerDao.findByMobileNo(username);
        }
        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer loggedInCustomer = opt.get();

        // Fetch order
        Order order = oDao.findById(orderId)
                .orElseThrow(() -> new OrderException("No order exists with given OrderId " + orderId));

        // Check if the order belongs to this customer
        if (!order.getCustomer().getCustomerId().equals(loggedInCustomer.getCustomerId())) {
            throw new LoginException("Unauthorized! You can only cancel your own orders.");
        }

        //  Handle status-based cancellation
        if (order.getOrderStatus() == OrderStatusValues.PENDING) {
            order.setOrderStatus(OrderStatusValues.CANCELLED);
            return oDao.save(order);

        } else if (order.getOrderStatus() == OrderStatusValues.SUCCESS) {
            order.setOrderStatus(OrderStatusValues.CANCELLED);

            // Restore product quantities when order is cancelled
            List<CartItem> cartItemsList = order.getOrdercartItems();

            for (CartItem cartItem : cartItemsList) {
                int restoredQty = cartItem.getCartProduct().getQuantity() + cartItem.getCartItemQuantity();
                cartItem.getCartProduct().setQuantity(restoredQty);

                if (cartItem.getCartProduct().getStatus() == ProductStatus.OUTOFSTOCK) {
                    cartItem.getCartProduct().setStatus(ProductStatus.AVAILABLE);
                }
            }

            return oDao.save(order);
        }
        else {
            throw new OrderException("Order was already cancelled");
        }
    }

    @Override
    public Order updateOrderByOrder(OrderDTO orderdto, Integer orderId, String token)
            throws OrderException, LoginException, CustomerNotFoundException {

        // Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token. Kindly login again.");
        }

        //  Extract username from token
        String username = jwtServices.extractUsername(token);

        // Fetch logged-in customer
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            opt = customerDao.findByMobileNo(username);
        }
        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer loggedInCustomer = opt.get();

        //  Fetch existing order
        Order existingOrder = oDao.findById(orderId)
                .orElseThrow(() -> new OrderException("No order exists with given OrderId " + orderId));

        //  Verify if order belongs to logged-in customer
        if (!existingOrder.getCustomer().getCustomerId().equals(loggedInCustomer.getCustomerId())) {
            throw new LoginException("Unauthorized! You can only update your own orders.");
        }

        // Validate card details
        String usersCardNumber = loggedInCustomer.getCreditCard().getCardNumber();
        String userGivenCardNumber = orderdto.getCardNumber().getCardNumber();

        if (!(usersCardNumber.equals(userGivenCardNumber)
                && orderdto.getCardNumber().getCardValidity()
                .equals(loggedInCustomer.getCreditCard().getCardValidity())
                && orderdto.getCardNumber().getCardCVV()
                .equals(loggedInCustomer.getCreditCard().getCardCVV()))) {
            throw new OrderException("Incorrect card details provided.");
        }

        // Update order details
        existingOrder.setCardNumber(orderdto.getCardNumber().getCardNumber());
        existingOrder.setAddress(existingOrder.getCustomer().getAddress().get(orderdto.getAddressType()));
        existingOrder.setOrderStatus(OrderStatusValues.SUCCESS);

        // Validate product stock & update quantity
        List<CartItem> cartItemsList = existingOrder.getOrdercartItems();
        for (CartItem cartItem : cartItemsList) {
            int remainingQuantity = cartItem.getCartProduct().getQuantity() - cartItem.getCartItemQuantity();

            if (remainingQuantity < 0 || cartItem.getCartProduct().getStatus() == ProductStatus.OUTOFSTOCK) {
                // remove product from cart if it's out of stock
                CartDTO cartdto = new CartDTO();
                cartdto.setProductId(cartItem.getCartProduct().getProductId());
                cartservicei.removeProductFromCart(cartdto, token);
                throw new OrderException("Product " + cartItem.getCartProduct().getProductName() + " is OUT OF STOCK");
            }

            cartItem.getCartProduct().setQuantity(remainingQuantity);

            if (cartItem.getCartProduct().getQuantity() == 0) {
                cartItem.getCartProduct().setStatus(ProductStatus.OUTOFSTOCK);
            }
        }

        return oDao.save(existingOrder);

    }
    @Override
    public List<Order> getAllOrdersByDate(LocalDate date, String token)
            throws OrderException, LoginException, CustomerNotFoundException {

        //  Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        //  Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token. Kindly login again.");
        }

        //  Extract username from token
        String username = jwtServices.extractUsername(token);

        // Fetch logged-in customer
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            opt = customerDao.findByMobileNo(username);
        }
        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer loggedInCustomer = opt.get();

        // Fetch all orders for the given date
        List<Order> listOfOrdersOnTheDay = oDao.findByDate(date);

        // Filter orders belonging to this logged-in customer
        List<Order> filteredOrders = listOfOrdersOnTheDay.stream()
                .filter(order -> order.getCustomer().getCustomerId()
                        .equals(loggedInCustomer.getCustomerId()))
                .collect(Collectors.toList());

        if (filteredOrders.isEmpty()) {
            throw new OrderException("No orders found for this date: " + date);
        }

        return filteredOrders;
    }

    @Override
    public Customer getCustomerByOrderid(Integer orderId, String token)
            throws OrderException, LoginException, CustomerNotFoundException {

        //  Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        //  Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token. Kindly login again.");
        }

        //  Extract username from token
        String username = jwtServices.extractUsername(token);

        //  Fetch logged-in customer
        Optional<Customer> optCustomer = customerDao.findByEmailId(username);
        if (optCustomer.isEmpty()) {
            optCustomer = customerDao.findByMobileNo(username);
        }
        if (optCustomer.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer loggedInCustomer = optCustomer.get();

        // Fetch order by orderId
        Order order = oDao.findById(orderId)
                .orElseThrow(() -> new OrderException("No Order exists with orderId " + orderId));

        // Check if this order belongs to the logged-in customer
        if (!order.getCustomer().getCustomerId().equals(loggedInCustomer.getCustomerId())) {
            throw new LoginException("Unauthorized access: You cannot view another customer's order.");
        }

        // Return customer info for this order
        return order.getCustomer();
    }


}
