
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.entity.*;
import com.rasoikatta.rasoitrack.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class DashboardSummaryService {

    private final UserRepository userRepository;
    private final CustomerMembershipRepository membershipRepository;
    private final MealAttendanceRepository attendanceRepository;
    private final MonthlyBillRepository billRepository;
    private final BillVersionRepository billVersionRepository;
    private final PaymentRepository paymentRepository;
    private final ContactMessageRepository contactMessageRepository;
    private final CustomerAbsenceRequestRepository absenceRepository;
    private final NotificationRepository notificationRepository;

    public DashboardSummaryService(
            UserRepository userRepository,
            CustomerMembershipRepository membershipRepository,
            MealAttendanceRepository attendanceRepository,
            MonthlyBillRepository billRepository,
            BillVersionRepository billVersionRepository,
            PaymentRepository paymentRepository,
            ContactMessageRepository contactMessageRepository,
            CustomerAbsenceRequestRepository absenceRepository,
            NotificationRepository notificationRepository) {

        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.attendanceRepository = attendanceRepository;
        this.billRepository = billRepository;
        this.billVersionRepository = billVersionRepository;
        this.paymentRepository = paymentRepository;
        this.contactMessageRepository = contactMessageRepository;
        this.absenceRepository = absenceRepository;
        this.notificationRepository = notificationRepository;
    }

    // ADMIN DASHBOARD
    public Map<String, Object> getAdminDashboard(String email) {

        getActiveUser(email, User.Role.ADMIN);

        List<User> owners =
                userRepository.findAllByRole(User.Role.OWNER);

        List<User> customers =
                userRepository.findAllByRole(User.Role.CUSTOMER);

        long pendingMessages =
                contactMessageRepository.findAll().stream()
                        .filter(message ->
                                message.getStatus()
                                        == ContactMessage.Status.PENDING)
                        .count();

        long readMessages =
                contactMessageRepository.findAll().stream()
                        .filter(message ->
                                message.getStatus()
                                        == ContactMessage.Status.READ)
                        .count();

        long repliedMessages =
                contactMessageRepository.findAll().stream()
                        .filter(message ->
                                message.getStatus()
                                        == ContactMessage.Status.REPLIED)
                        .count();

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("totalOwners", owners.size());
        response.put("activeOwners", countActiveUsers(owners));
        response.put("inactiveOwners",
                owners.size() - countActiveUsers(owners));

        response.put("totalCustomers", customers.size());
        response.put("activeCustomers", countActiveUsers(customers));
        response.put("inactiveCustomers",
                customers.size() - countActiveUsers(customers));

        response.put("totalContactMessages",
                pendingMessages + readMessages + repliedMessages);
        response.put("pendingContactMessages", pendingMessages);
        response.put("readContactMessages", readMessages);
        response.put("repliedContactMessages", repliedMessages);

        response.put("generatedAt", java.time.LocalDateTime.now());

        return response;
    }

    // OWNER DASHBOARD
    public Map<String, Object> getOwnerDashboard(String email) {

        getActiveUser(email, User.Role.OWNER);

        LocalDate today = LocalDate.now();

        List<User> customers =
                userRepository.findAllByRole(User.Role.CUSTOMER);

        List<CustomerMembership> memberships =
                membershipRepository.findAll();

        long activeMemberships = memberships.stream()
                .filter(membership ->
                        membership.getMembershipStatus()
                                == CustomerMembership.MembershipStatus.ACTIVE)
                .count();

        List<MealAttendance> todayAttendance =
                attendanceRepository
                        .findAllByAttendanceDateOrderByCustomer_UserIdAscMealTypeAsc(
                                today);

        long presentMeals = todayAttendance.stream()
                .filter(record ->
                        record.getAttendanceStatus()
                                == MealAttendance.AttendanceStatus.PRESENT)
                .count();

        long missedMeals = todayAttendance.stream()
                .filter(record ->
                        record.getAttendanceStatus()
                                == MealAttendance.AttendanceStatus.MISSED)
                .count();

        long pendingAbsenceRequests =
                absenceRepository
                        .findAllByRequestStatusOrderByCreatedAtAsc(
                                CustomerAbsenceRequest.RequestStatus.PENDING
                        )
                        .size();

        BigDecimal totalConfirmedBills = BigDecimal.ZERO;
        BigDecimal totalPaymentsReceived = BigDecimal.ZERO;
        BigDecimal totalAmountLeft = BigDecimal.ZERO;

        long confirmedBillCount = 0;
        long unpaidBillCount = 0;
        long lateBillCount = 0;

        List<MonthlyBill> bills = billRepository.findAll();

        for (MonthlyBill bill : bills) {

            if (bill.getBillStatus()
                    != MonthlyBill.BillStatus.CONFIRMED) {
                continue;
            }

            BillVersion version =
                    billVersionRepository
                            .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                                    bill.getBillId(),
                                    BillVersion.VersionStatus.CONFIRMED
                            )
                            .orElse(null);

            if (version == null || version.getGrandTotal() == null) {
                continue;
            }

            BigDecimal paid =
                    paymentRepository.calculateTotalPaymentsForBill(
                            bill.getBillId());

            if (paid == null) {
                paid = BigDecimal.ZERO;
            }

            BigDecimal amountLeft = version.getGrandTotal()
                    .subtract(paid)
                    .max(BigDecimal.ZERO);

            confirmedBillCount++;

            totalConfirmedBills =
                    totalConfirmedBills.add(version.getGrandTotal());

            totalPaymentsReceived =
                    totalPaymentsReceived.add(paid);

            totalAmountLeft =
                    totalAmountLeft.add(amountLeft);

            if (amountLeft.signum() > 0) {
                unpaidBillCount++;

                if (bill.getDueDate() != null
                        && bill.getDueDate().isBefore(today)) {
                    lateBillCount++;
                }
            }
        }

        Map<String, Object> attendance = new LinkedHashMap<>();

        attendance.put("date", today);
        attendance.put("totalRecordedMeals", todayAttendance.size());
        attendance.put("presentMeals", presentMeals);
        attendance.put("missedMeals", missedMeals);

        Map<String, Object> billing = new LinkedHashMap<>();

        billing.put("confirmedBillCount", confirmedBillCount);
        billing.put("unpaidBillCount", unpaidBillCount);
        billing.put("lateBillCount", lateBillCount);
        billing.put("totalConfirmedBills", totalConfirmedBills);
        billing.put("totalPaymentsReceived", totalPaymentsReceived);
        billing.put("totalAmountLeftToPay", totalAmountLeft);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("totalCustomers", customers.size());
        response.put("activeCustomers", countActiveUsers(customers));
        response.put("inactiveCustomers",
                customers.size() - countActiveUsers(customers));

        response.put("activeMemberships", activeMemberships);
        response.put("attendanceToday", attendance);
        response.put("billingSummary", billing);
        response.put("pendingAbsenceRequests", pendingAbsenceRequests);
        response.put("generatedAt", java.time.LocalDateTime.now());

        return response;
    }

    // CUSTOMER DASHBOARD
    public Map<String, Object> getCustomerDashboard(String email) {

        User customer = getActiveUser(email, User.Role.CUSTOMER);

        LocalDate today = LocalDate.now();

        List<CustomerMembership> memberships =
                membershipRepository
                        .findAllByCustomer_UserIdOrderByJoiningDateDesc(
                                customer.getUserId());

        CustomerMembership latestMembership =
                memberships.isEmpty() ? null : memberships.get(0);

        List<MonthlyBill> allBills =
                billRepository
                        .findAllByCustomer_UserIdOrderByBillingStartDateDesc(
                                customer.getUserId());

        List<Map<String, Object>> billSummaries = new ArrayList<>();

        BigDecimal totalAmountLeft = BigDecimal.ZERO;

        Map<String, Object> currentBill = null;
        LocalDate nextPaymentDueDate = null;

        for (MonthlyBill bill : allBills) {

            if (bill.getBillStatus()
                    != MonthlyBill.BillStatus.CONFIRMED) {
                continue;
            }

            BillVersion version =
                    billVersionRepository
                            .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                                    bill.getBillId(),
                                    BillVersion.VersionStatus.CONFIRMED
                            )
                            .orElse(null);

            if (version == null || version.getGrandTotal() == null) {
                continue;
            }

            BigDecimal paid =
                    paymentRepository.calculateTotalPaymentsForBill(
                            bill.getBillId());

            if (paid == null) {
                paid = BigDecimal.ZERO;
            }

            BigDecimal amountLeft = version.getGrandTotal()
                    .subtract(paid)
                    .max(BigDecimal.ZERO);

            totalAmountLeft =
                    totalAmountLeft.add(amountLeft);

            Map<String, Object> billData = new LinkedHashMap<>();

            billData.put("billId", bill.getBillId());
            billData.put("billType", bill.getBillType().name());
            billData.put("billingStartDate", bill.getBillingStartDate());
            billData.put("billingEndDate", bill.getBillingEndDate());
            billData.put("dueDate", bill.getDueDate());
            billData.put("grandTotal", version.getGrandTotal());
            billData.put("paymentsReceived", paid);
            billData.put("amountLeftToPay", amountLeft);
            billData.put("paymentStatus", bill.getPaymentStatus().name());

            billSummaries.add(billData);

            boolean coversToday =
                    bill.getBillingStartDate() != null
                    && bill.getBillingEndDate() != null
                    && !today.isBefore(bill.getBillingStartDate())
                    && !today.isAfter(bill.getBillingEndDate());

            if (coversToday) {
                currentBill = billData;
            }

            if (amountLeft.signum() > 0
                    && bill.getDueDate() != null
                    && (nextPaymentDueDate == null
                    || bill.getDueDate().isBefore(nextPaymentDueDate))) {

                nextPaymentDueDate = bill.getDueDate();
            }
        }

        List<MealAttendance> todayAttendance =
                attendanceRepository
                        .findAllByCustomer_UserIdAndAttendanceDateOrderByMealType(
                                customer.getUserId(),
                                today);

        long presentMeals = todayAttendance.stream()
                .filter(record ->
                        record.getAttendanceStatus()
                                == MealAttendance.AttendanceStatus.PRESENT)
                .count();

        long missedMeals = todayAttendance.stream()
                .filter(record ->
                        record.getAttendanceStatus()
                                == MealAttendance.AttendanceStatus.MISSED)
                .count();

        long pendingAbsenceRequests =
                absenceRepository
                        .findAllByCustomer_UserIdOrderByStartDateDesc(
                                customer.getUserId())
                        .stream()
                        .filter(request ->
                                request.getRequestStatus()
                                        == CustomerAbsenceRequest.RequestStatus.PENDING)
                        .count();

        long unreadNotifications =
                notificationRepository.countByRecipientUser_UserIdAndIsRead(
                        customer.getUserId(),
                        false
                );

        Map<String, Object> membershipData = null;

        if (latestMembership != null) {

            membershipData = new LinkedHashMap<>();

            membershipData.put("membershipId",
                    latestMembership.getMembershipId());
            membershipData.put("joiningDate",
                    latestMembership.getJoiningDate());
            membershipData.put("leavingDate",
                    latestMembership.getLeavingDate());
            membershipData.put("membershipStatus",
                    latestMembership.getMembershipStatus().name());
        }

        Map<String, Object> attendance = new LinkedHashMap<>();

        attendance.put("date", today);
        attendance.put("recordedMeals", todayAttendance.size());
        attendance.put("presentMeals", presentMeals);
        attendance.put("missedMeals", missedMeals);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("customerId", customer.getUserId());
        response.put("customerName", customer.getFullName());
        response.put("membership", membershipData);
        response.put("currentBill", currentBill);
        response.put("recentBills",
                billSummaries.stream().limit(5).toList());
        response.put("totalAmountLeftToPay", totalAmountLeft);
        response.put("nextPaymentDueDate", nextPaymentDueDate);
        response.put("attendanceToday", attendance);
        response.put("pendingAbsenceRequests", pendingAbsenceRequests);
        response.put("unreadNotifications", unreadNotifications);
        response.put("generatedAt", java.time.LocalDateTime.now());

        return response;
    }

    private User getActiveUser(String email, User.Role requiredRole) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User account not found."));

        if (user.getRole() != requiredRole) {
            throw new IllegalArgumentException(
                    "You do not have permission to view this dashboard.");
        }

        if (user.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Your account is inactive.");
        }

        return user;
    }

    private long countActiveUsers(List<User> users) {

        return users.stream()
                .filter(user ->
                        user.getAccountStatus()
                                == User.AccountStatus.ACTIVE)
                .count();
    }
}
