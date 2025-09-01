package com.masai.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import antlr.Token;
import com.masai.Config.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.masai.exception.CustomerException;
import com.masai.exception.CustomerNotFoundException;
import com.masai.exception.LoginException;
import com.masai.models.Address;
import com.masai.models.Cart;
import com.masai.models.CreditCard;
import com.masai.models.Customer;
import com.masai.models.CustomerDTO;
import com.masai.models.CustomerUpdateDTO;
import com.masai.models.Order;
import com.masai.models.SessionDTO;
import com.masai.models.UserSession;
import com.masai.repository.CustomerDao;
import com.masai.repository.SessionDao;

@Service
public class CustomerServiceImpl implements CustomerService{
	
	@Autowired
	private CustomerDao customerDao;
	
	@Autowired
	private LoginLogoutService loginService;
	
	@Autowired
	private SessionDao sessionDao;

    @Autowired
    private JwtServices jwtServices;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

	
	
	// Method to add a new customer
	
	@Override
	public Customer addCustomer(Customer customer) {

		customer.setCreatedOn(LocalDateTime.now());
		
		Cart c = new Cart();
		
		System.out.println(c);
		
//		System.out.println(c.getProducts().size());
		
		customer.setCustomerCart(c);
		
		customer.setOrders(new ArrayList<Order>());

		Optional<Customer> existing = customerDao.findByMobileNo(customer.getMobileNo());
		
		if(existing.isPresent())
			throw new CustomerException("Customer already exists. Please try to login with your mobile no");
		
		customerDao.save(customer);
		
		return customer;
	}

	
	
	// Method to get a customer by mobile number
    @Override
    public Customer getLoggedInCustomerDetails(String token) {
        //  Extract username from JWT
        if (token == null || token.trim().isEmpty()) {
            throw new LoginException("Missing token. Please login first.");
        }

        //  Validate token first
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired token");
        }

        //  Extract username from token
        String username = jwtServices.extractUsername(token);
        if (username == null || username.isEmpty()) {
            throw new LoginException("Invalid token - username not found");
        }

        // Fetch customer by username (assuming username = email or mobile)
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            // If username is mobile no, you can try searching by mobile instead:
            opt = customerDao.findByMobileNo(username);
            if (opt.isEmpty()) {
                throw new CustomerNotFoundException("Customer does not exist with username: " + username);
            }
        }

        return opt.get();
    }






    // Method to get all customers - only seller or admin can get all customers - check validity of seller token

    @Override
    public List<Customer> getAllCustomers(String token) throws CustomerNotFoundException {
        // Remove Bearer prefix
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // Validate token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token");
        }

        // (Optional) extract username for logging/debugging
        String username = jwtServices.extractUsername(token);
        System.out.println("Request made by: " + username);

        // Fetch customers
        List<Customer> customers = customerDao.findAll();
        if (customers.isEmpty()) {
            throw new CustomerNotFoundException("No record exists");
        }

        return customers;
    }




    // Method to update entire customer details - either mobile number or email id should be correct

    @Override
    public Customer updateCustomer(CustomerUpdateDTO customerDTO, String token)
            throws CustomerNotFoundException {

        //  Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        //  Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token");
        }

        //  Extract username (subject) from token
        String username = jwtTokenProvider.getUsername(token);

        //  Fetch customer by username (email or mobile)
        Optional<Customer> loggedInCustomerOpt = customerDao.findByEmailId(username);
        if (loggedInCustomerOpt.isEmpty()) {
            loggedInCustomerOpt = customerDao.findByMobileNo(username);
        }

        if (loggedInCustomerOpt.isEmpty()) {
            throw new CustomerNotFoundException("Customer not found for logged-in user: " + username);
        }

        Customer existingCustomer = loggedInCustomerOpt.get();

        // . Partial update (only non-null fields)
        if (customerDTO.getFirstName() != null) {
            existingCustomer.setFirstName(customerDTO.getFirstName());
        }

        if (customerDTO.getLastName() != null) {
            existingCustomer.setLastName(customerDTO.getLastName());
        }

        if (customerDTO.getEmailId() != null) {
            // (Optional) Check for duplicate email before updating
            customerDao.findByEmailId(customerDTO.getEmailId())
                    .filter(c -> !c.getCustomerId().equals(existingCustomer.getCustomerId()))
                    .ifPresent(c -> { throw new CustomerException("Email already in use by another customer"); });
            existingCustomer.setEmailId(customerDTO.getEmailId());
        }

        if (customerDTO.getMobileNo() != null) {
            // (Optional) Check for duplicate mobile before updating
            customerDao.findByMobileNo(customerDTO.getMobileNo())
                    .filter(c -> !c.getCustomerId().equals(existingCustomer.getCustomerId()))
                    .ifPresent(c -> { throw new CustomerException("Mobile number already in use by another customer"); });
            existingCustomer.setMobileNo(customerDTO.getMobileNo());
        }

        if (customerDTO.getPassword() != null) {
            // (Optional) Hash password before saving
            existingCustomer.setPassword(customerDTO.getPassword());
        }

        if (customerDTO.getAddress() != null) {
            for (Map.Entry<String, Address> entry : customerDTO.getAddress().entrySet()) {
                existingCustomer.getAddress().put(entry.getKey(), entry.getValue());
            }
        }

        //  Save and return updated customer
        return customerDao.save(existingCustomer);
    }



    // Method to update customer mobile number - details updated for current logged in user

    @Override
    public Customer updateCustomerMobileNoOrEmailId(CustomerUpdateDTO customerUpdateDTO, String token) throws CustomerNotFoundException {
        // Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // Validate token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token");
        }

        // Extract username (email/phone depending on what you store in token)
        String username = jwtServices.extractUsername(token);

        // Fetch customer by username (instead of using session table)
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer existingCustomer = opt.get();

        //  Update email if provided
        if (customerUpdateDTO.getEmailId() != null) {
            existingCustomer.setEmailId(customerUpdateDTO.getEmailId());
        }

        //  Always update mobile number
        existingCustomer.setMobileNo(customerUpdateDTO.getMobileNo());

        // Save updated customer
        customerDao.save(existingCustomer);

        return existingCustomer;
    }


    // Method to update password - based on current token
	
	@Override
	public SessionDTO updateCustomerPassword(CustomerDTO customerDTO, String token) {
		
		
		if(token.contains("customer") == false) {
			throw new LoginException("Invalid session token for customer");
		}
			
		
		loginService.checkTokenStatus(token);
		
		UserSession user = sessionDao.findByToken(token).get();
		
		Optional<Customer> opt = customerDao.findById(user.getUserId());
		
		if(opt.isEmpty())
			throw new CustomerNotFoundException("Customer does not exist");
		
		Customer existingCustomer = opt.get();
		
		
		if(customerDTO.getMobileId().equals(existingCustomer.getMobileNo()) == false) {
			throw new CustomerException("Verification error. Mobile number does not match");
		}
		
		existingCustomer.setPassword(customerDTO.getPassword());
		
		customerDao.save(existingCustomer);
		
		SessionDTO session = new SessionDTO();
		
		session.setToken(token);
		
		loginService.logoutCustomer(String.valueOf(session));
		
		session.setMessage("Updated password and logged out. Login again with new password");
		
		return session;

	}
	
	
	// Method to add/update Address

    @Override
    public Customer updateAddress(Address address, String type, String token) throws CustomerException {
        // Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token");
        }

        // Extract username (subject) from token
        String username = jwtServices.extractUsername(token);

        // Fetch logged-in customer
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            opt = customerDao.findByMobileNo(username);
        }

        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer existingCustomer = opt.get();

        // Update address type (e.g., "home", "work")
        existingCustomer.getAddress().put(type, address);

        // Save and return updated customer
        return customerDao.save(existingCustomer);
    }


    // Method to update Credit card
    @Override
    public Customer updateCreditCardDetails(String token, CreditCard card) throws CustomerException {
        // Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token");
        }

        // Extract username (subject) from JWT
        String username = jwtServices.extractUsername(token);

        // Fetch logged-in customer
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            opt = customerDao.findByMobileNo(username);
        }

        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer existingCustomer = opt.get();

        // Update credit card details
        existingCustomer.setCreditCard(card);

        // Save and return updated customer
        return customerDao.save(existingCustomer);
    }



    // Method to delete a customer by mobile id
    @Override
    public SessionDTO deleteCustomer(CustomerDTO customerDTO, String token) throws CustomerNotFoundException {
        //  Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        //  Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token");
        }

        //  Extract username (subject) from JWT
        String username = jwtServices.extractUsername(token);

        // Fetch logged-in customer
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            opt = customerDao.findByMobileNo(username);
        }

        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer existingCustomer = opt.get();

        //  Verify provided credentials (mobile + password)
        if (!existingCustomer.getMobileNo().equals(customerDTO.getMobileId()) ||
                !existingCustomer.getPassword().equals(customerDTO.getPassword())) {
            throw new CustomerException("Verification error in deleting account. Please re-check details");
        }

        //  Delete customer record
        customerDao.delete(existingCustomer);

        //  Build response (manual logout is optional with JWT since it is stateless)
        SessionDTO session = new SessionDTO();
        session.setToken(token);
        session.setMessage("Customer account deleted successfully. Please discard your token.");

        return session;
    }


    @Override
    public Customer deleteAddress(String type, String token) throws CustomerException, CustomerNotFoundException {
        //  Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        //  Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token");
        }

        // Extract username (email or mobile) from JWT
        String username = jwtServices.extractUsername(token);

        // Fetch logged-in customer using email or mobile
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            opt = customerDao.findByMobileNo(username);
        }

        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer existingCustomer = opt.get();

        // Validate address type existence
        if (!existingCustomer.getAddress().containsKey(type)) {
            throw new CustomerException("Address type does not exist");
        }

        //  Remove the address type
        existingCustomer.getAddress().remove(type);

        //Save updated customer and return
        return customerDao.save(existingCustomer);
    }

    @Override
    public List<Order> getCustomerOrders(String token) throws CustomerException {
        //  Remove Bearer prefix if present
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        //  Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired JWT token");
        }

        // Extract username (email or mobile) from JWT
        String username = jwtServices.extractUsername(token);

        // Fetch logged-in customer using email or mobile
        Optional<Customer> opt = customerDao.findByEmailId(username);
        if (opt.isEmpty()) {
            opt = customerDao.findByMobileNo(username);
        }

        if (opt.isEmpty()) {
            throw new CustomerNotFoundException("Customer does not exist");
        }

        Customer existingCustomer = opt.get();

        //  Fetch customer orders
        List<Order> myOrders = existingCustomer.getOrders();

        if (myOrders == null || myOrders.isEmpty()) {
            throw new CustomerException("No orders found");
        }

        return myOrders;
    }

	
	
	
	

}
