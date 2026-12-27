
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.repository.BillBalanceTransferRepository;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.PaymentAllocationRepository;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillPaymentStatusServiceTests {

    @Mock
    private PaymentAllocationRepository allocationRepository;

    @Mock
    private BillVersionRepository billVersionRepository;

    @Mock
    private MonthlyBillRepository monthlyBillRepository;

    @Mock
    private BillBalanceTransferRepository balanceTransferRepository;

    private BillPaymentStatusService service;

    private MonthlyBill bill;

    private BillVersion confirmedVersion;

    @BeforeEach
    void setUp() {

        service = new BillPaymentStatusService(
                allocationRepository,
                billVersionRepository,
                monthlyBillRepository,
                balanceTransferRepository
        );

        bill = new MonthlyBill();
        bill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);
        bill.setPaymentStatus(MonthlyBill.PaymentStatus.PENDING);

        confirmedVersion = new BillVersion();
        confirmedVersion.setVersionStatus(
                BillVersion.VersionStatus.CONFIRMED
        );
        confirmedVersion.setGrandTotal(new BigDecimal("3000.00"));
    }

    private void prepareConfirmedBill() {

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(bill));

        when(balanceTransferRepository.existsBySourceBill_BillId(1L))
                .thenReturn(false);

        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        1L,
                        BillVersion.VersionStatus.CONFIRMED
                ))
                .thenReturn(Optional.of(confirmedVersion));
    }

    @Test
    void missingBillShouldThrowException() {

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.refreshPaymentStatus(1L)
        );

        assertEquals("Bill not found: 1", exception.getMessage());

        verifyNoInteractions(
                balanceTransferRepository,
                billVersionRepository,
                allocationRepository
        );
    }

    @Test
    void transferredSourceBillShouldBeMarkedPaid() {

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(bill));

        when(balanceTransferRepository.existsBySourceBill_BillId(1L))
                .thenReturn(true);

        service.refreshPaymentStatus(1L);

        assertEquals(
                MonthlyBill.PaymentStatus.PAID,
                bill.getPaymentStatus()
        );

        verify(monthlyBillRepository).save(bill);

        verifyNoInteractions(billVersionRepository, allocationRepository);
    }

    @Test
    void billWithoutConfirmedVersionShouldNotChangeStatus() {

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(bill));

        when(balanceTransferRepository.existsBySourceBill_BillId(1L))
                .thenReturn(false);

        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        1L,
                        BillVersion.VersionStatus.CONFIRMED
                ))
                .thenReturn(Optional.empty());

        service.refreshPaymentStatus(1L);

        assertEquals(
                MonthlyBill.PaymentStatus.PENDING,
                bill.getPaymentStatus()
        );

        verify(monthlyBillRepository, never()).save(any());
        verifyNoInteractions(allocationRepository);
    }

    @Test
    void zeroPaymentShouldMarkBillPending() {

        prepareConfirmedBill();

        when(allocationRepository.calculateTotalAllocatedForBill(1L))
                .thenReturn(BigDecimal.ZERO);

        service.refreshPaymentStatus(1L);

        assertEquals(
                MonthlyBill.PaymentStatus.PENDING,
                bill.getPaymentStatus()
        );

        verify(monthlyBillRepository).save(bill);
    }

    @Test
    void partialPaymentShouldMarkBillPartial() {

        prepareConfirmedBill();

        when(allocationRepository.calculateTotalAllocatedForBill(1L))
                .thenReturn(new BigDecimal("1200.00"));

        service.refreshPaymentStatus(1L);

        assertEquals(
                MonthlyBill.PaymentStatus.PARTIAL,
                bill.getPaymentStatus()
        );

        verify(monthlyBillRepository).save(bill);
    }

    @Test
    void fullPaymentShouldMarkBillPaid() {

        prepareConfirmedBill();

        when(allocationRepository.calculateTotalAllocatedForBill(1L))
                .thenReturn(new BigDecimal("3000.00"));

        service.refreshPaymentStatus(1L);

        assertEquals(
                MonthlyBill.PaymentStatus.PAID,
                bill.getPaymentStatus()
        );

        verify(monthlyBillRepository).save(bill);
    }

    @Test
    void overpaymentShouldAlsoMarkBillPaid() {

        prepareConfirmedBill();

        when(allocationRepository.calculateTotalAllocatedForBill(1L))
                .thenReturn(new BigDecimal("3500.00"));

        service.refreshPaymentStatus(1L);

        assertEquals(
                MonthlyBill.PaymentStatus.PAID,
                bill.getPaymentStatus()
        );

        verify(monthlyBillRepository).save(bill);
    }

    @Test
    void nullAllocatedAmountShouldBeTreatedAsZero() {

        prepareConfirmedBill();

        when(allocationRepository.calculateTotalAllocatedForBill(1L))
                .thenReturn(null);

        service.refreshPaymentStatus(1L);

        assertEquals(
                MonthlyBill.PaymentStatus.PENDING,
                bill.getPaymentStatus()
        );

        verify(monthlyBillRepository).save(bill);
    }
}
