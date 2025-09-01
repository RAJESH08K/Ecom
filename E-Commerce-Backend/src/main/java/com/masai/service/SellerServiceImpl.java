package com.masai.service;

import java.util.List;
import java.util.Optional;

import com.masai.Config.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.masai.exception.LoginException;
import com.masai.exception.SellerException;
import com.masai.models.Seller;
import com.masai.models.SellerDTO;
import com.masai.models.SessionDTO;
import com.masai.models.UserSession;
import com.masai.repository.SellerDao;
import com.masai.repository.SessionDao;

@Service
public class SellerServiceImpl implements SellerService {
	
	@Autowired
	private SellerDao sellerDao;
	
	@Autowired
	private LoginLogoutService loginService;
	
	@Autowired
	private SessionDao sessionDao;

    @Autowired
    private JwtServices jwtServices;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;
	

	@Override
	public Seller addSeller(Seller seller) {
		
		Seller add= sellerDao.save(seller);
		
		return add;
	}

	@Override
	public List<Seller> getAllSellers() throws SellerException {
		
		List<Seller> sellers= sellerDao.findAll();
		
		if(sellers.size()>0) {
			return sellers;
		}
		else throw new SellerException("No Seller Found !");
		
	}

	@Override
	public Seller getSellerById(Integer sellerId) {
		
		Optional<Seller> seller=sellerDao.findById(sellerId);
		
		if(seller.isPresent()) {
			return seller.get();
		}
		else throw new SellerException("Seller not found for this ID: "+sellerId);
	}

    @Override
    public Seller updateSeller(Seller seller, String token) {

        // 1. Validate Token using JwtService
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired token.");
        }

        // 2. Extract seller mobile from token
        String sellerMobile = jwtServices.extractUsername(token);

        //  3. Fetch logged-in seller from DB
        Seller loggedInSeller = sellerDao.findByMobile(sellerMobile)
                .orElseThrow(() -> new SellerException("Seller not found with mobile: " + sellerMobile));

        // 4. Ensure the seller being updated is the same as the logged-in seller
        if (!loggedInSeller.getSellerId().equals(seller.getSellerId())) {
            throw new LoginException("You are not authorized to update this seller's details.");
        }

        // 5. Update seller details
        seller.setSellerId(loggedInSeller.getSellerId()); // Make sure ID remains consistent
        Seller updatedSeller = sellerDao.save(seller);

        return updatedSeller;
    }


    @Override
    public Seller deleteSellerById(Integer sellerId, String token) {

        // 1. Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired token.");
        }

        // 2. Extract seller's mobile/username from token
        String sellerMobile = jwtServices.extractUsername(token);

        // 3. Fetch the logged-in seller from DB
        Seller loggedInSeller = sellerDao.findByMobile(sellerMobile)
                .orElseThrow(() -> new SellerException("Seller not found with mobile: " + sellerMobile));

        // 4. Check if sellerId matches the logged-in seller's ID
        if (!loggedInSeller.getSellerId().equals(sellerId)) {
            throw new LoginException("You are not authorized to delete another seller's account.");
        }

        // 5. Delete the seller
        sellerDao.delete(loggedInSeller);



        return loggedInSeller;
    }

    @Override
    public Seller updateSellerMobile(SellerDTO sellerdto, String token) throws SellerException {

        // 1. Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired token.");
        }

        // 2. Extract seller's mobile/username from token
        String sellerMobile = jwtServices.extractUsername(token);

        // 3. Fetch the logged-in seller from DB
        Seller existingSeller = sellerDao.findByMobile(sellerMobile)
                .orElseThrow(() -> new SellerException("Seller not found with mobile: " + sellerMobile));

        // 4. Validate password
        if (!existingSeller.getPassword().equals(sellerdto.getPassword())) {
            throw new SellerException("Error occurred in updating mobile. Please enter correct password.");
        }

        // 5. Update mobile and save
        existingSeller.setMobile(sellerdto.getMobile());
        return sellerDao.save(existingSeller);
    }


    @Override
    public Seller getSellerByMobile(String mobile, String token) throws SellerException {

        // 1. Validate JWT token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired token.");
        }

        // 2. (Optional) Verify token belongs to a seller
        String sellerMobileFromToken = jwtServices.extractUsername(token);
        if (sellerMobileFromToken == null || sellerMobileFromToken.isEmpty()) {
            throw new LoginException("Unable to extract seller information from token.");
        }

        // 3. Fetch seller by provided mobile
        Seller existingSeller = sellerDao.findByMobile(mobile)
                .orElseThrow(() -> new SellerException("Seller not found with given mobile"));

        return existingSeller;
    }


    @Override
    public Seller getCurrentlyLoggedInSeller(String token) throws SellerException {

        // 1. Validate token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired token.");
        }

        // 2. Extract seller mobile/username from token
        String sellerMobileFromToken = jwtServices.extractUsername(token);
        if (sellerMobileFromToken == null || sellerMobileFromToken.isEmpty()) {
            throw new LoginException("Unable to extract seller information from token.");
        }

        // 3. Fetch the seller from DB using mobile from token
        Seller existingSeller = sellerDao.findByMobile(sellerMobileFromToken)
                .orElseThrow(() -> new SellerException("Seller not found for mobile: " + sellerMobileFromToken));

        return existingSeller;
    }



    // Method to update password - based on current token

    @Override
    public SessionDTO updateSellerPassword(SellerDTO sellerDTO, String token) {

        // 1. Validate token
        if (!jwtTokenProvider.validateToken(token)) {
            throw new LoginException("Invalid or expired token.");
        }

        // 2. Extract seller mobile/username from token
        String sellerMobileFromToken = jwtServices.extractUsername(token);
        if (sellerMobileFromToken == null || sellerMobileFromToken.isEmpty()) {
            throw new LoginException("Unable to extract seller information from token.");
        }

        // 3. Fetch seller from DB
        Seller existingSeller = sellerDao.findByMobile(sellerMobileFromToken)
                .orElseThrow(() -> new SellerException("Seller does not exist"));

        // 4. Verify mobile number matches the one in request
        if (!sellerDTO.getMobile().equals(existingSeller.getMobile())) {
            throw new SellerException("Verification error. Mobile number does not match");
        }

        // 5. Update password
        existingSeller.setPassword(sellerDTO.getPassword());
        sellerDao.save(existingSeller);

        // 6. Prepare SessionDTO response
        SessionDTO session = new SessionDTO();
        session.setToken(token); // You may choose to nullify token here to enforce logout in frontend
        session.setMessage("Password updated successfully. Please login again with new password.");

        return session;
    }

}
