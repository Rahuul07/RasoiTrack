
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.RecordPaymentRequest;
import com.rasoikatta.rasoitrack.entity.*;
import com.rasoikatta.rasoitrack.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class PaymentAllocationService {

    private final PaymentAllocationRepository allocationRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final BillBalanceTransferRepository balanceTransferRepository;

    public PaymentAllocationService(
            PaymentAllocationRepository allocationRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            BillBalanceTransferRepository balanceTransferRepository) {

        this.allocationRepository = allocationRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.balanceTransferRepository = balanceTransferRepository;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void allocatePayment(
            Payment payment,
            RecordPaymentRequest request) {

        String mode = request.getAllocationMode() == null
                ? "AUTO"
                : request.getAllocationMode().trim().toUpperCase();

        Long customerId = payment.getCustomer().getUserId();

        /*
         * Lock every bill for this customer in bill ID order.
         * Concurrent payments for the same customer must wait here
         * before checking or allocating any bill balance.
         */
        List<MonthlyBill> lockedBills =
                monthlyBillRepository.findAllByCustomerIdForUpdate(customerId);

        if ("AUTO".equals(mode)) {
            allocateAutomatically(payment, lockedBills);
        } else if ("MANUAL".equals(mode)) {
            allocateManually(payment, request.getAllocations(), lockedBills);
        } else {
            throw new IllegalArgumentException(
                    "Allocation mode must be AUTO or MANUAL.");
        }
    }

    private void allocateAutomatically(
            Payment payment,
            List<MonthlyBill> lockedBills) {

        // Oldest eligible billing period first.
        lockedBills.sort(
                Comparator.comparing(MonthlyBill::getBillingStartDate)
                        .thenComparing(MonthlyBill::getBillId));

        BigDecimal remaining = payment.getAmountPaid();

        for (MonthlyBill bill : lockedBills) {

            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }

            BigDecimal billBalance = getBillBalance(bill);

            if (billBalance.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            BigDecimal allocationAmount = remaining.min(billBalance);

            saveAllocation(payment, bill, allocationAmount);

            remaining = remaining.subtract(allocationAmount);
        }

        if (remaining.compareTo(BigDecimal.ZERO) > 0) {
            throw new IllegalArgumentException(
                    "Payment exceeds the customer's total unpaid confirmed bills. "
                            + "Unallocated amount: " + remaining);
        }
    }

    private void allocateManually(
            Payment payment,
            List<RecordPaymentRequest.ManualAllocation> allocations,
            List<MonthlyBill> lockedBills) {

        if (allocations == null || allocations.isEmpty()) {
            throw new IllegalArgumentException(
                    "At least one bill allocation is required for manual mode.");
        }

        Map<Long, MonthlyBill> lockedBillsById = new HashMap<>();

        for (MonthlyBill bill : lockedBills) {
            lockedBillsById.put(bill.getBillId(), bill);
        }

        BigDecimal totalAllocated = BigDecimal.ZERO;
        Set<Long> allocatedBillIds = new HashSet<>();

        for (RecordPaymentRequest.ManualAllocation item : allocations) {

            if (item.getBillId() == null || item.getAmount() == null
                    || item.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException(
                        "Each allocation must have a valid bill ID and positive amount.");
            }

            if (!allocatedBillIds.add(item.getBillId())) {
                throw new IllegalArgumentException(
                        "A bill cannot appear more than once in manual allocations.");
            }

            MonthlyBill bill = lockedBillsById.get(item.getBillId());

            if (bill == null) {
                MonthlyBill requestedBill = monthlyBillRepository
                        .findById(item.getBillId())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Bill not found: " + item.getBillId()));

                if (!requestedBill.getCustomer().getUserId()
                        .equals(payment.getCustomer().getUserId())) {
                    throw new IllegalArgumentException(
                            "You cannot allocate payment to another customer's bill.");
                }

                throw new IllegalArgumentException(
                        "Bill could not be locked for payment allocation. Please retry.");
            }

            if (balanceTransferRepository.existsBySourceBill_BillId(
                    bill.getBillId())) {
                throw new IllegalArgumentException(
                        "This bill's remaining balance has already been transferred "
                                + "to another bill. Allocate payment to the newer bill.");
            }

            BigDecimal billBalance = getBillBalance(bill);

            if (item.getAmount().compareTo(billBalance) > 0) {
                throw new IllegalArgumentException(
                        "Allocation exceeds the remaining amount of bill "
                                + bill.getBillId());
            }

            saveAllocation(payment, bill, item.getAmount());

            totalAllocated = totalAllocated.add(item.getAmount());
        }

        if (totalAllocated.compareTo(payment.getAmountPaid()) != 0) {
            throw new IllegalArgumentException(
                    "Manual allocations must equal the total payment amount.");
        }
    }

    private BigDecimal getBillBalance(MonthlyBill bill) {

        if (bill.getBillStatus() != MonthlyBill.BillStatus.CONFIRMED) {
            return BigDecimal.ZERO;
        }

        // A source bill is no longer separately payable after transfer.
        if (balanceTransferRepository.existsBySourceBill_BillId(
                bill.getBillId())) {
            return BigDecimal.ZERO;
        }

        BillVersion confirmedVersion =
                billVersionRepository
                        .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                                bill.getBillId(),
                                BillVersion.VersionStatus.CONFIRMED)
                        .orElse(null);

        if (confirmedVersion == null) {
            return BigDecimal.ZERO;
        }

        BigDecimal paid =
                allocationRepository.calculateTotalAllocatedForBill(
                        bill.getBillId());

        if (paid == null) {
            paid = BigDecimal.ZERO;
        }

        BigDecimal balance =
                confirmedVersion.getGrandTotal().subtract(paid);

        return balance.max(BigDecimal.ZERO);
    }

    private void saveAllocation(
            Payment payment,
            MonthlyBill bill,
            BigDecimal amount) {

        PaymentAllocation allocation = new PaymentAllocation();

        allocation.setPayment(payment);
        allocation.setBill(bill);
        allocation.setAllocatedAmount(amount);

        allocationRepository.save(allocation);
    }
}
