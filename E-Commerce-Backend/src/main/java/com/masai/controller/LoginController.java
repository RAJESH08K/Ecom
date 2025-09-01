package com.masai.controller;

import javax.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.masai.models.Customer;
import com.masai.models.CustomerDTO;
import com.masai.models.Seller;
import com.masai.models.SellerDTO;

import com.masai.service.CustomerService;
import com.masai.service.LoginLogoutService;
import com.masai.service.SellerService;

@RestController
public class LoginController {
	
	@Autowired
	private CustomerService customerService;
	
	@Autowired
	private LoginLogoutService loginService;
	
	@Autowired
	private SellerService sellerService;

	
	// Handler to register a new customer
	
	@PostMapping(value = "/register/customer", consumes = "application/json")
	public ResponseEntity<Customer> registerAccountHandler(@Valid @RequestBody Customer customer) {
		return new ResponseEntity<>(customerService.addCustomer(customer), HttpStatus.CREATED);
	}
	
	// Handler to login a user



    @PostMapping(value = "/login/customer", consumes = "application/json")
    public ResponseEntity<String> loginCustomerHandler(@Valid @RequestBody CustomerDTO customerdto){
        // Old: return new ResponseEntity<>(loginService.loginCustomer(customerdto), HttpStatus.ACCEPTED);
        String jwt = loginService.loginCustomer(customerdto); // return JWT instead of session
        return new ResponseEntity<>(jwt, HttpStatus.OK);
    }
	
	
	// Handler to logout a user

    @PostMapping(value = "/logout/customer", consumes = "application/json")
    public ResponseEntity<String> logoutCustomerHandler(@RequestBody String bearerToken){
        // return new ResponseEntity<>(loginService.logoutCustomer(sessionToken), HttpStatus.ACCEPTED);

        try {
            String token = bearerToken.replace("Bearer ", "");
            loginService.logoutCustomer(token);
            return ResponseEntity.ok("Logged out successfully");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

    }
	
	
	
	
	/*********** SELLER REGISTER LOGIN LOGOUT HANDLER ************/
	
	@PostMapping(value = "/register/seller", consumes = "application/json")
	public ResponseEntity<Seller> registerSellerAccountHandler(@Valid @RequestBody Seller seller) {
		return new ResponseEntity<>(sellerService.addSeller(seller), HttpStatus.CREATED);
	}
	
	
	// Handler to login a user



	@PostMapping(value = "/login/seller", consumes = "application/json")
	public ResponseEntity<String> loginSellerHandler(@Valid @RequestBody SellerDTO seller){
		// old return new ResponseEntity<>(loginService.loginSeller(seller), HttpStatus.ACCEPTED);
        String jwt = loginService.loginSeller(seller); // return JWT instead of session
        return new ResponseEntity<>(jwt, HttpStatus.OK);
	}


		
	// Handler to logout a user
		
	@PostMapping(value = "/logout/seller", consumes = "application/json")
	public ResponseEntity<String> logoutSellerHandler(@RequestBody String bearerToken) {
        // return new ResponseEntity<>(loginService.logoutSeller(sessionToken), HttpStatus.ACCEPTED);
        try {
            String token = bearerToken.replace("Bearer ", "");
            loginService.logoutCustomer(token);
            return ResponseEntity.ok("Logged out successfully");
        } catch (Exception e) {
            throw new RuntimeException(e);

        }
    }

}
