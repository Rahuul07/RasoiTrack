
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.PaymentAllocationRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.BillBalanceTransferRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class BillPaymentStatusService {

    private final PaymentAllocationRepository allocationRepository;
    private final BillVersionRepository billVersionRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final BillBalanceTransferRepository balanceTransferRepository;

    public BillPaymentStatusService(
            PaymentAllocationRepository allocationRepository,
            BillVersionRepository billVersionRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillBalanceTransferRepository balanceTransferRepository) {

        this.allocationRepository = allocationRepository;
        this.billVersionRepository = billVersionRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.balanceTransferRepository = balanceTransferRepository;
    }

    @Transactional
    public void refreshPaymentStatus(Long billId) {

        MonthlyBill bill = monthlyBillRepository.findById(billId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Bill not found: " + billId));

        // A transferred source balance is no longer payable on this bill.
        if (balanceTransferRepository.existsBySourceBill_BillId(billId)) {
            bill.setPaymentStatus(MonthlyBill.PaymentStatus.PAID);
            monthlyBillRepository.save(bill);
            return;
        }

        BillVersion confirmedVersion =
                billVersionRepository
                        .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                                billId,
                                BillVersion.VersionStatus.CONFIRMED)
                        .orElse(null);

        if (confirmedVersion == null) {
            return;
        }

        BigDecimal grandTotal = confirmedVersion.getGrandTotal();

        BigDecimal totalPaid =
                allocationRepository.calculateTotalAllocatedForBill(billId);

        if (totalPaid == null) {
            totalPaid = BigDecimal.ZERO;
        }

        if (totalPaid.compareTo(grandTotal) >= 0) {
            bill.setPaymentStatus(MonthlyBill.PaymentStatus.PAID);
        } else if (totalPaid.compareTo(BigDecimal.ZERO) > 0) {
            bill.setPaymentStatus(MonthlyBill.PaymentStatus.PARTIAL);
        } else {
            bill.setPaymentStatus(MonthlyBill.PaymentStatus.PENDING);
        }

        monthlyBillRepository.save(bill);
    }
}
