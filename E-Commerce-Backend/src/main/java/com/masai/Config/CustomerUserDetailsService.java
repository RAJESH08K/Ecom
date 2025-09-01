package com.masai.Config;

import com.masai.models.Customer;
import com.masai.repository.CustomerDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomerUserDetailsService implements UserDetailsService {

    @Autowired
    private CustomerDao customerDao;

    @Override
    public UserDetails loadUserByUsername(String mobileId) throws UsernameNotFoundException {
        // Find customer by mobile number
        Customer customer = customerDao.findByMobileNo(mobileId)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with mobile no: " + mobileId));

        // Build Spring Security user object
        return User.builder()
                .username(customer.getMobileNo())      // login with mobile no
                .password(customer.getPassword())      // already encoded in DB (BCrypt)
                .roles("USER")                         // assign default role
                .build();
    }
}
