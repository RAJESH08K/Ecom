package com.masai.service;

import com.masai.models.CustomerDTO;
import com.masai.models.SellerDTO;
import com.masai.models.SessionDTO;
import com.masai.models.UserSession;


public interface LoginLogoutService {
	
	public String loginCustomer(CustomerDTO customer);


   public  void logoutCustomer(String token);

    public void checkTokenStatus(String token);
	
//	public void deleteExpiredTokens();
	
	
	public String loginSeller(SellerDTO seller);
	
	public void logoutSeller(String token);
	
	
}
