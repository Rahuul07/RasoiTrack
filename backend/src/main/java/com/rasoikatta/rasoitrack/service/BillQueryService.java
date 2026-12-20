
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.BillItemResponse;
import com.rasoikatta.rasoitrack.dto.MonthlyBillResponse;
import com.rasoikatta.rasoitrack.entity.*;
import com.rasoikatta.rasoitrack.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class BillQueryService {

    private final UserRepository userRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final BillItemRepository billItemRepository;
    private final PaymentRepository paymentRepository;

    public BillQueryService(
            UserRepository userRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            BillItemRepository billItemRepository,
            PaymentRepository paymentRepository) {

        this.userRepository = userRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.billItemRepository = billItemRepository;
        this.paymentRepository = paymentRepository;
    }

    // OWNER: View all bills.
    public List<Map<String, Object>> getAllBillsForOwner(String ownerEmail) {

        getActiveUser(ownerEmail, User.Role.OWNER);

        List<MonthlyBill> bills = monthlyBillRepository.findAll();

        bills.sort(
                Comparator.comparing(
                        MonthlyBill::getBillingStartDate,
                        Comparator.nullsLast(Comparator.reverseOrder())
                )
        );

        List<Map<String, Object>> responses = new ArrayList<>();

        for (MonthlyBill bill : bills) {
            responses.add(buildBillDetails(bill, false));
        }

        return responses;
    }

    // OWNER: View one bill with items and payment history.
    public Map<String, Object> getBillForOwner(
            Long billId, String ownerEmail) {

        getActiveUser(ownerEmail, User.Role.OWNER);

        MonthlyBill bill = findBill(billId);

        return buildBillDetails(bill, false);
    }

    // CUSTOMER: View only their own bills.
    public List<Map<String, Object>> getBillsForCustomer(
            String customerEmail) {

        User customer = getActiveUser(
                customerEmail, User.Role.CUSTOMER);

        List<MonthlyBill> bills =
                monthlyBillRepository
                        .findAllByCustomer_UserIdOrderByBillingStartDateDesc(
                                customer.getUserId());

        List<Map<String, Object>> responses = new ArrayList<>();

        for (MonthlyBill bill : bills) {
            if (bill.getBillStatus() == MonthlyBill.BillStatus.CONFIRMED) {
                responses.add(buildBillDetails(bill, true));
            }
        }

        return responses;
    }

    // CUSTOMER: View one of their own bills.
    public Map<String, Object> getBillForCustomer(
            Long billId, String customerEmail) {

        User customer = getActiveUser(
                customerEmail, User.Role.CUSTOMER);

        MonthlyBill bill = findBill(billId);

        if (!bill.getCustomer().getUserId().equals(customer.getUserId())) {
            throw new IllegalArgumentException(
                    "You are not allowed to view this bill.");
        }

        if (bill.getBillStatus() != MonthlyBill.BillStatus.CONFIRMED) {
            throw new IllegalArgumentException(
                    "This bill is not available for customer viewing.");
        }

        return buildBillDetails(bill, true);
    }

    private User getActiveUser(String email, User.Role requiredRole) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User account not found."));

        if (user.getRole() != requiredRole) {
            throw new IllegalArgumentException(
                    "You do not have permission to perform this action.");
        }

        if (user.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Your account is inactive.");
        }

        return user;
    }

    private MonthlyBill findBill(Long billId) {

        if (billId == null || billId <= 0) {
            throw new IllegalArgumentException("Invalid bill ID.");
        }

        return monthlyBillRepository.findById(billId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Bill not found."));
    }

    private Map<String, Object> buildBillDetails(
            MonthlyBill bill, boolean customerView) {

        BillVersion version;

        if (customerView) {
            version = billVersionRepository
                    .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                            bill.getBillId(),
                            BillVersion.VersionStatus.CONFIRMED)
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Confirmed bill version not found."));
        } else {
            version = billVersionRepository
                    .findFirstByMonthlyBill_BillIdOrderByVersionNumberDesc(
                            bill.getBillId())
                    .orElseThrow(() ->
                            new IllegalArgumentException(
                                    "Bill version not found."));
        }

        List<BillItem> billItems =
                billItemRepository
                        .findAllByBillVersion_VersionIdOrderByBillItemIdAsc(
                                version.getVersionId());

        MonthlyBillResponse billResponse = new MonthlyBillResponse();

        billResponse.setBillId(bill.getBillId());
        billResponse.setCustomerId(bill.getCustomer().getUserId());
        billResponse.setCustomerName(bill.getCustomer().getFullName());

        billResponse.setBillType(bill.getBillType().name());
        billResponse.setBillingStartDate(bill.getBillingStartDate());
        billResponse.setBillingEndDate(bill.getBillingEndDate());
        billResponse.setDueDate(bill.getDueDate());

        billResponse.setMonthlyFee(bill.getMonthlyFee());
        billResponse.setTotalBeforeDeductions(
                version.getTotalBeforeDeductions());
        billResponse.setTotalDeductions(version.getTotalDeductions());
        billResponse.setGrandTotal(version.getGrandTotal());

        BigDecimal paymentsReceived =
                paymentRepository.calculateTotalPaymentsForBill(
                        bill.getBillId());

        if (paymentsReceived == null) {
            paymentsReceived = BigDecimal.ZERO;
        }

        BigDecimal amountLeft = version.getGrandTotal()
                .subtract(paymentsReceived)
                .max(BigDecimal.ZERO);

        billResponse.setTotalPaymentsReceived(paymentsReceived);
        billResponse.setAmountLeftToPay(amountLeft);

        billResponse.setPaymentStatus(bill.getPaymentStatus().name());
        billResponse.setBillStatus(bill.getBillStatus().name());
        billResponse.setVersionNumber(version.getVersionNumber());

        List<BillItemResponse> itemResponses = billItems.stream()
                .map(item -> {
                    BillItemResponse itemResponse =
                            new BillItemResponse();

                    itemResponse.setBillItemId(item.getBillItemId());
                    itemResponse.setItemType(item.getItemType().name());
                    itemResponse.setDescription(item.getDescription());
                    itemResponse.setQuantity(item.getQuantity());
                    itemResponse.setUnitPrice(item.getUnitPrice());
                    itemResponse.setTotalAmount(item.getTotalAmount());
                    itemResponse.setServiceDate(item.getServiceDate());

                    return itemResponse;
                })
                .toList();

        billResponse.setItems(itemResponses);
        billResponse.setRemarks(bill.getRemarks());
        billResponse.setCreatedAt(bill.getCreatedAt());

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("bill", billResponse);
        result.put("versionStatus", version.getVersionStatus().name());

        List<Payment> payments =
                paymentRepository
                        .findAllByMonthlyBill_BillIdOrderByPaymentDateDesc(
                                bill.getBillId());

        List<Map<String, Object>> paymentResponses = new ArrayList<>();

        for (Payment payment : payments) {

            Map<String, Object> paymentDetails = new LinkedHashMap<>();

            paymentDetails.put("amountPaid", payment.getAmountPaid());
            paymentDetails.put(
                    "paymentMethod",
                    payment.getPaymentMethod().name());
            paymentDetails.put(
                    "transactionReference",
                    payment.getTransactionReference());
            paymentDetails.put("paymentDate", payment.getPaymentDate());
            paymentDetails.put(
                    "receivedBy",
                    payment.getReceivedBy() != null
                            ? payment.getReceivedBy().getFullName()
                            : null);
            paymentDetails.put("createdAt", payment.getCreatedAt());

            paymentResponses.add(paymentDetails);
        }

        result.put("payments", paymentResponses);

        return result;
    }
}
