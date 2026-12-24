
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.BillBalanceTransferRepository;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.PaymentAllocationRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PreviousBalanceService {

    private final UserRepository userRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final BillBalanceTransferRepository balanceTransferRepository;

    public PreviousBalanceService(
            UserRepository userRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            PaymentAllocationRepository paymentAllocationRepository,
            BillBalanceTransferRepository balanceTransferRepository) {

        this.userRepository = userRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.balanceTransferRepository = balanceTransferRepository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> calculatePreviousBalance(
            Long customerId,
            LocalDate beforeDate,
            String ownerEmail) {

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Owner account not found."));

        if (owner.getRole() != User.Role.OWNER
                || owner.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Only an active Owner can calculate previous balances.");
        }

        if (customerId == null || beforeDate == null) {
            throw new IllegalArgumentException(
                    "Customer ID and reference date are required.");
        }

        User customer = userRepository.findById(customerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer not found."));

        if (customer.getRole() != User.Role.CUSTOMER) {
            throw new IllegalArgumentException(
                    "Previous balances can only be calculated for customers.");
        }

        List<MonthlyBill> bills =
                monthlyBillRepository
                        .findAllByCustomer_UserIdOrderByBillingStartDateDesc(
                                customerId);

        List<Map<String, Object>> billBalances = new ArrayList<>();

        BigDecimal totalPreviousBalance = BigDecimal.ZERO;

        for (MonthlyBill bill : bills) {

            if (bill.getBillStatus() != MonthlyBill.BillStatus.CONFIRMED
                    || bill.getBillingEndDate() == null
                    || !bill.getBillingEndDate().isBefore(beforeDate)) {
                continue;
            }

            BillVersion confirmedVersion =
                    billVersionRepository
                            .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                                    bill.getBillId(),
                                    BillVersion.VersionStatus.CONFIRMED)
                            .orElse(null);

            if (confirmedVersion == null
                    || confirmedVersion.getGrandTotal() == null) {
                continue;
            }

            BigDecimal allocated =
                    paymentAllocationRepository
                            .calculateTotalAllocatedForBill(bill.getBillId());

            if (allocated == null) {
                allocated = BigDecimal.ZERO;
            }

            BigDecimal transferred =
                    balanceTransferRepository
                            .calculateTransferredAmountForSourceBill(
                                    bill.getBillId());

            if (transferred == null) {
                transferred = BigDecimal.ZERO;
            }

            BigDecimal amountLeft = confirmedVersion.getGrandTotal()
                    .subtract(allocated)
                    .subtract(transferred)
                    .max(BigDecimal.ZERO);

            if (amountLeft.signum() <= 0) {
                continue;
            }

            Map<String, Object> billBalance = new LinkedHashMap<>();

            billBalance.put("billId", bill.getBillId());
            billBalance.put("billType", bill.getBillType().name());
            billBalance.put("billingStartDate", bill.getBillingStartDate());
            billBalance.put("billingEndDate", bill.getBillingEndDate());
            billBalance.put("grandTotal", confirmedVersion.getGrandTotal());
            billBalance.put("paymentsReceived", allocated);
            billBalance.put("transferredAmount", transferred);
            billBalance.put("amountLeftToPay", amountLeft);

            billBalances.add(billBalance);

            totalPreviousBalance =
                    totalPreviousBalance.add(amountLeft);
        }

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("customerId", customer.getUserId());
        response.put("customerName", customer.getFullName());
        response.put("calculatedBeforeDate", beforeDate);
        response.put("previousBalanceCount", billBalances.size());
        response.put("totalPreviousBalance", totalPreviousBalance);
        response.put("bills", billBalances);

        return response;
    }
}
