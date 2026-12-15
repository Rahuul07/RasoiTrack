package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.CustomerAttendanceResponse;
import com.rasoikatta.rasoitrack.entity.MealAttendance;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.MealAttendanceRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class CustomerAttendanceService {

    private final MealAttendanceRepository mealAttendanceRepository;
    private final UserRepository userRepository;

    public CustomerAttendanceService(
            MealAttendanceRepository mealAttendanceRepository,
            UserRepository userRepository
    ) {
        this.mealAttendanceRepository = mealAttendanceRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<CustomerAttendanceResponse> getMyAttendance(
            String customerEmail,
            LocalDate startDate,
            LocalDate endDate
    ) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException(
                    "Start date and end date are required."
            );
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date."
            );
        }

        User customer = userRepository.findByEmail(
                customerEmail.toLowerCase()
        ).orElseThrow(() ->
                new IllegalArgumentException("Customer account not found.")
        );

        if (customer.getRole() != User.Role.CUSTOMER) {
            throw new IllegalArgumentException(
                    "Only customers can access this attendance information."
            );
        }

        if (customer.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Your account is inactive."
            );
        }

        List<MealAttendance> attendanceRecords =
                mealAttendanceRepository
                        .findAllByCustomer_UserIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                                customer.getUserId(),
                                startDate,
                                endDate
                        );

        return attendanceRecords.stream()
                .map(CustomerAttendanceResponse::from)
                .toList();
    }
}