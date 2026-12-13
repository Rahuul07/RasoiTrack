
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.RegisterRequest;
import com.rasoikatta.rasoitrack.dto.CreateOwnerRequest;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // Public registration: always creates a CUSTOMER.
    @Transactional
    public User registerCustomer(RegisterRequest request) {

        String email = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException(
                "An account with this email already exists."
            );
        }

        String phone = request.getPhone();

        if (phone != null && !phone.isBlank()) {
            phone = phone.trim();

            if (userRepository.existsByPhone(phone)) {
                throw new IllegalArgumentException(
                    "An account with this phone number already exists."
                );
            }
        } else {
            phone = null;
        }

        User user = new User();

        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));

        user.setRole(User.Role.CUSTOMER);
        user.setAccountStatus(User.AccountStatus.ACTIVE);

        return userRepository.save(user);
    }

    // Admin creates an OWNER account.
    @Transactional
    public User createOwner(CreateOwnerRequest request) {

        String email = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException(
                "An account with this email already exists."
            );
        }

        String phone = request.getPhone();

        if (phone != null && !phone.isBlank()) {
            phone = phone.trim();

            if (userRepository.existsByPhone(phone)) {
                throw new IllegalArgumentException(
                    "An account with this phone number already exists."
                );
            }
        } else {
            phone = null;
        }

        User owner = new User();

        owner.setFullName(request.getFullName().trim());
        owner.setEmail(email);
        owner.setPhone(phone);
        owner.setPasswordHash(passwordEncoder.encode(request.getPassword()));

        owner.setRole(User.Role.OWNER);
        owner.setAccountStatus(User.AccountStatus.ACTIVE);

        return userRepository.save(owner);
    }

    // Admin views all Owners.
    @Transactional(readOnly = true)
    public List<User> getAllOwners() {
        return userRepository.findAllByRole(User.Role.OWNER);
    }

    // Admin activates or deactivates an Owner.
    @Transactional
    public User updateOwnerStatus(Long ownerId, boolean active) {

        User owner = userRepository
            .findByUserIdAndRole(ownerId, User.Role.OWNER)
            .orElseThrow(() ->
                new IllegalArgumentException("Owner account not found.")
            );

        owner.setAccountStatus(
            active ? User.AccountStatus.ACTIVE : User.AccountStatus.INACTIVE
        );

        return userRepository.save(owner);
    }

    // Admin views all Customers.
    @Transactional(readOnly = true)
    public List<User> getAllCustomers() {
        return userRepository.findAllByRole(User.Role.CUSTOMER);
    }

    // Admin activates or deactivates a Customer.
    @Transactional
    public User updateCustomerStatus(Long customerId, boolean active) {

        User customer = userRepository
            .findByUserIdAndRole(customerId, User.Role.CUSTOMER)
            .orElseThrow(() ->
                new IllegalArgumentException("Customer account not found.")
            );

        customer.setAccountStatus(
            active ? User.AccountStatus.ACTIVE : User.AccountStatus.INACTIVE
        );

        return userRepository.save(customer);
    }
}
