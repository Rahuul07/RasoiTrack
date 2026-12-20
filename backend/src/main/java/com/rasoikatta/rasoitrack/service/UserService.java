
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.RegisterRequest;
import com.rasoikatta.rasoitrack.dto.CreateOwnerRequest;
import com.rasoikatta.rasoitrack.entity.Notification;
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
    private final NotificationService notificationService;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            NotificationService notificationService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificationService = notificationService;
    }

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

        User savedCustomer = userRepository.save(user);

        notificationService.createNotification(
                savedCustomer.getUserId(),
                "Welcome to RasoiTrack",
                "Your RasoiTrack customer account has been created successfully. "
                        + "Please contact the mess Owner to activate your membership.",
                Notification.NotificationType.GENERAL,
                "USER",
                savedCustomer.getUserId()
        );

        List<User> owners = userRepository.findAllByRole(User.Role.OWNER);

        for (User owner : owners) {
            if (owner.getAccountStatus() == User.AccountStatus.ACTIVE) {
                notificationService.createNotification(
                        owner.getUserId(),
                        "New customer registered",
                        savedCustomer.getFullName()
                                + " has registered a RasoiTrack customer account. "
                                + "Please review the account and create a membership when appropriate.",
                        Notification.NotificationType.GENERAL,
                        "USER",
                        savedCustomer.getUserId()
                );
            }
        }

        return savedCustomer;
    }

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

    @Transactional(readOnly = true)
    public List<User> getAllOwners() {
        return userRepository.findAllByRole(User.Role.OWNER);
    }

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

    @Transactional(readOnly = true)
    public List<User> getAllCustomers() {
        return userRepository.findAllByRole(User.Role.CUSTOMER);
    }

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
