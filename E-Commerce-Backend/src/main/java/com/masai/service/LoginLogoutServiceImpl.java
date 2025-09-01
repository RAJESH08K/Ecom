package com.masai.service;

import java.time.LocalDateTime;
import java.util.*;

import com.masai.Config.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import com.masai.exception.LoginException;
import com.masai.models.CustomerDTO;
import com.masai.models.SellerDTO;
import com.masai.models.SessionDTO;
import com.masai.models.UserSession;
import com.masai.repository.CustomerDao;
import com.masai.repository.SellerDao;
import com.masai.repository.SessionDao;

@Service
public class LoginLogoutServiceImpl implements LoginLogoutService {

    private final Set<String> tokenBlacklist = new HashSet<>();

    @Autowired
    private SessionDao sessionDao;

    @Autowired
    private CustomerDao customerDao;

    @Autowired
    private SellerDao sellerDao;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtServices jwtService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;
    // Method to login a customer

    @Override
    public String loginCustomer(CustomerDTO loginCustomer) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(loginCustomer.getMobileId(), loginCustomer.getPassword()));

        if (authentication.isAuthenticated()) {
            return jwtService.generateToken(loginCustomer.getMobileId());
        } else {
            throw new LoginException("Invalid username/password supplied");
        }

    }


    // Method to logout a customer

    @Override
    public void logoutCustomer(String token) {
        tokenBlacklist.add(token);
    }


    // Method to check status of session token


    @Override
    public void checkTokenStatus(String token) {

        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired token. Please login again.");
        }


    }



    // Method to login a valid seller and generate a seller token

    @Override
    public String loginSeller(SellerDTO seller) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(seller.getMobile(), seller.getPassword()));

        if (authentication.isAuthenticated()) {
            return jwtService.generateToken(seller.getMobile());
        } else {
            throw new LoginException("Invalid username/password supplied");
        }
    }


    // Method to logout a seller and delete his session token

    @Override
    public void logoutSeller(String token) {

        tokenBlacklist.add(token);
    }


    // Method to delete expired tokens

//	@Override
//	public void deleteExpiredTokens() {
//
//		System.out.println("Inside delete tokens");
//
//		List<UserSession> users = sessionDao.findAll();
//
//		System.out.println(users);
//
//		if(users.size() > 0) {
//			for(UserSession user:users) {
//				System.out.println(user.getUserId());
//				LocalDateTime endTime = user.getSessionEndTime();
//				if(endTime.isBefore(LocalDateTime.now())) {
//					System.out.println(user.getUserId());
//					sessionDao.delete(user);
//				}
//			}
//		}
//	}


	
}
