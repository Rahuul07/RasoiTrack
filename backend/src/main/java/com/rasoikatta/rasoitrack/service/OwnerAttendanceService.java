
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.MarkAttendanceRequest;
import com.rasoikatta.rasoitrack.entity.AttendanceChangeHistory;
import com.rasoikatta.rasoitrack.entity.MealAttendance;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.AttendanceChangeHistoryRepository;
import com.rasoikatta.rasoitrack.repository.MealAttendanceRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class OwnerAttendanceService {

    private final MealAttendanceRepository attendanceRepository;
    private final AttendanceChangeHistoryRepository historyRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public OwnerAttendanceService(
            MealAttendanceRepository attendanceRepository,
            AttendanceChangeHistoryRepository historyRepository,
            UserRepository userRepository,
            NotificationService notificationService
    ) {
        this.attendanceRepository = attendanceRepository;
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    private User getActiveOwner(String ownerEmail) {

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Owner account not found"));

        if (owner.getRole() != User.Role.OWNER
                || owner.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Only an active Owner can manage attendance");
        }

        return owner;
    }

    private User getActiveCustomer(Long customerId) {

        User customer = userRepository
                .findByUserIdAndRole(customerId, User.Role.CUSTOMER)
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer not found"));

        if (customer.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException("Customer account is inactive");
        }

        return customer;
    }

    @Transactional
    public MealAttendance markAttendance(
            MarkAttendanceRequest request,
            String ownerEmail) {

        User owner = getActiveOwner(ownerEmail);
        User customer = getActiveCustomer(request.getCustomerId());

        if (request.getAttendanceDate().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Future attendance cannot be marked");
        }

        boolean alreadyExists = attendanceRepository
                .findByCustomer_UserIdAndAttendanceDateAndMealType(
                        customer.getUserId(),
                        request.getAttendanceDate(),
                        request.getMealType()
                ).isPresent();

        if (alreadyExists) {
            throw new IllegalArgumentException(
                    "Attendance is already recorded for this customer, date and meal");
        }

        MealAttendance attendance = new MealAttendance();

        attendance.setCustomer(customer);
        attendance.setAttendanceDate(request.getAttendanceDate());
        attendance.setMealType(request.getMealType());
        attendance.setAttendanceStatus(request.getAttendanceStatus());
        attendance.setMarkedBy(owner);
        attendance.setRemarks(request.getRemarks());

        MealAttendance savedAttendance = attendanceRepository.save(attendance);

        notificationService.createNotification(
                customer.getUserId(),
                "Attendance updated",
                "Your " + attendance.getMealType()
                        + " attendance for " + attendance.getAttendanceDate()
                        + " has been marked as "
                        + attendance.getAttendanceStatus() + ".",
                com.rasoikatta.rasoitrack.entity.Notification.NotificationType.ATTENDANCE,
                "MEAL_ATTENDANCE",
                attendance.getAttendanceId()
        );

        return savedAttendance;
    }

    @Transactional
    public MealAttendance correctAttendance(
            Long attendanceId,
            MealAttendance.AttendanceStatus newStatus,
            String reason,
            String ownerEmail) {

        User owner = getActiveOwner(ownerEmail);

        if (newStatus == null) {
            throw new IllegalArgumentException(
                    "New attendance status is required");
        }

        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException(
                    "Correction reason is required");
        }

        if (reason.length() > 255) {
            throw new IllegalArgumentException(
                    "Correction reason cannot exceed 255 characters");
        }

        MealAttendance attendance = attendanceRepository.findById(attendanceId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Attendance record not found"));

        MealAttendance.AttendanceStatus oldStatus =
                attendance.getAttendanceStatus();

        if (oldStatus == newStatus) {
            throw new IllegalArgumentException(
                    "New status is the same as the existing status");
        }

        AttendanceChangeHistory history = new AttendanceChangeHistory();

        history.setAttendance(attendance);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(owner);
        history.setChangeReason(reason.trim());

        historyRepository.save(history);

        attendance.setAttendanceStatus(newStatus);

        MealAttendance savedAttendance = attendanceRepository.save(attendance);

        notificationService.createNotification(
                attendance.getCustomer().getUserId(),
                "Attendance corrected",
                "Your " + attendance.getMealType()
                        + " attendance for " + attendance.getAttendanceDate()
                        + " was changed from " + oldStatus
                        + " to " + newStatus
                        + ". Reason: " + reason.trim(),
                com.rasoikatta.rasoitrack.entity.Notification.NotificationType.ATTENDANCE,
                "MEAL_ATTENDANCE",
                attendance.getAttendanceId()
        );

        return savedAttendance;
    }

    @Transactional(readOnly = true)
    public List<MealAttendance> getCustomerAttendance(
            Long customerId,
            LocalDate startDate,
            LocalDate endDate) {

        getActiveCustomer(customerId);

        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Invalid attendance date range");
        }

        return attendanceRepository
                .findAllByCustomer_UserIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                        customerId, startDate, endDate);
    }

    @Transactional(readOnly = true)
    public List<MealAttendance> getAttendanceForDate(
            LocalDate attendanceDate,
            String ownerEmail) {

        getActiveOwner(ownerEmail);

        if (attendanceDate == null) {
            throw new IllegalArgumentException("Attendance date is required");
        }

        return attendanceRepository
                .findAllByAttendanceDateOrderByCustomer_UserIdAscMealTypeAsc(
                        attendanceDate);
    }

    @Transactional(readOnly = true)
    public List<AttendanceChangeHistory> getAttendanceHistory(
            Long attendanceId,
            String ownerEmail) {

        getActiveOwner(ownerEmail);

        if (!attendanceRepository.existsById(attendanceId)) {
            throw new IllegalArgumentException("Attendance record not found");
        }

        return historyRepository
                .findAllByAttendance_AttendanceIdOrderByChangedAtDesc(
                        attendanceId);
    }
}
