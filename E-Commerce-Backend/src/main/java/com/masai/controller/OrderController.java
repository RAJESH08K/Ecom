package com.masai.controller;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.validation.Valid;

import com.masai.exception.CustomerNotFoundException;
import com.masai.exception.LoginException;
import com.masai.exception.OrderException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.masai.models.Customer;
import com.masai.models.Order;
import com.masai.models.OrderDTO;
import com.masai.repository.OrderDao;
import com.masai.service.OrderService;

@RestController
public class OrderController {
	@Autowired
	private OrderDao oDao;
	
	@Autowired
	private OrderService oService;

    @PostMapping("/order/place")
    public String placeOrder(@RequestParam double total, @RequestParam String couponCode) {
        double finalAmount = oService.placeOrder(total, couponCode);
        return "Order placed successfully. Final Amount: " + finalAmount;
    }


	@PostMapping("/order/add")
	public ResponseEntity<Order> addTheNewOrder(@Valid @RequestBody OrderDTO odto,@RequestHeader("token") String token){
		
		Order savedorder = oService.saveOrder(odto,token);
		return new ResponseEntity<Order>(savedorder,HttpStatus.CREATED);
		
	}

    @GetMapping("/orders")
    public ResponseEntity<List<Order>> getAllOrders(
            @RequestHeader("Authorization") String token)
            throws OrderException, LoginException, CustomerNotFoundException {

        List<Order> listOfAllOrders = oService.getAllOrders(token);
        return new ResponseEntity<>(listOfAllOrders, HttpStatus.OK);
    }


    @GetMapping("/orders/{orderId}")
    public ResponseEntity<Order> getOrdersByOrderId(
            @PathVariable("orderId") Integer orderId,
            @RequestHeader("Authorization") String token) throws OrderException {

        Order order = oService.getOrderByOrderId(orderId, token);
        return new ResponseEntity<>(order, HttpStatus.OK);
    }


    @DeleteMapping("/orders/{orderId}")
	public Order cancelTheOrderByOrderId(@PathVariable("orderId") Integer orderId,@RequestHeader("token") String token){
		
		return oService.cancelOrderByOrderId(orderId,token);
	}
	
	@PutMapping("/orders/{orderId}")
	public ResponseEntity<Order> updateOrderByOrder(@Valid @RequestBody OrderDTO orderdto, @PathVariable("orderId") Integer orderId,@RequestHeader("token") String token){
		
		Order updatedOrder= oService.updateOrderByOrder(orderdto,orderId,token);
		
		return new ResponseEntity<Order>(updatedOrder,HttpStatus.ACCEPTED);
		
	}
    @GetMapping("/orders/by/date")
    public ResponseEntity<List<Order>> getOrdersByDate(
            @RequestParam("date") String date,
            @RequestHeader("Authorization") String token)
            throws OrderException, LoginException, CustomerNotFoundException {

        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd-MM-yyyy");
        LocalDate ld = LocalDate.parse(date, dtf);

        List<Order> listOfOrders = oService.getAllOrdersByDate(ld, token);
        return new ResponseEntity<>(listOfOrders, HttpStatus.OK);
    }


    @GetMapping("/customer/{orderId}")
    public ResponseEntity<Customer> getCustomerDetailsByOrderId(
            @PathVariable("orderId") Integer orderId,
            @RequestHeader("Authorization") String token)
            throws OrderException, LoginException, CustomerNotFoundException {

        Customer customer = oService.getCustomerByOrderid(orderId, token);
        return new ResponseEntity<>(customer, HttpStatus.OK);
    }


}
