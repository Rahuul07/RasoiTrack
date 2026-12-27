
package com.rasoikatta.rasoitrack;

import com.rasoikatta.rasoitrack.dto.RecordRefundRequest;
import com.rasoikatta.rasoitrack.entity.*;

import com.rasoikatta.rasoitrack.repository.*;
import com.rasoikatta.rasoitrack.service.NotificationService;
import com.rasoikatta.rasoitrack.service.RefundService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefundServiceTests {

    @Mock private RefundRepository refundRepository;
    @Mock private MonthlyBillRepository monthlyBillRepository;
    @Mock private BillVersionRepository billVersionRepository;
    @Mock private PaymentAllocationRepository paymentAllocationRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private RefundService refundService;

    private User owner() {
        User owner = new User();
        owner.setUserId(10L);
        owner.setEmail("owner@test.com");
        owner.setRole(User.Role.OWNER);
        owner.setAccountStatus(User.AccountStatus.ACTIVE);
        return owner;
    }

    private MonthlyBill confirmedBill() {
        MonthlyBill bill = new MonthlyBill();
        bill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);
        bill.setCustomer(new User());
        return bill;
    }

    private RecordRefundRequest request(BigDecimal amount) {
        RecordRefundRequest request = new RecordRefundRequest();
        request.setRefundAmount(amount);
        request.setRefundMethod(Refund.RefundMethod.CASH);
        request.setReason("Refund test");
        return request;
    }

    @Test
    void recordRefundShouldRejectMissingOwner() {
        when(userRepository.findByEmail("missing@test.com"))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> refundService.recordRefund(
                        1L, request(new BigDecimal("100")),
                        "missing@test.com"));
    }

    @Test
    void recordRefundShouldRejectMissingBill() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));
        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertEquals("Bill not found.",
                assertThrows(IllegalArgumentException.class,
                        () -> refundService.recordRefund(
                                1L, request(new BigDecimal("100")),
                                "owner@test.com")).getMessage());
    }

    @Test
    void recordRefundShouldRejectUnconfirmedBill() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        MonthlyBill bill = confirmedBill();
        bill.setBillStatus(MonthlyBill.BillStatus.DRAFT);

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(bill));

        assertEquals(
                "Refunds can only be recorded against a confirmed bill.",
                assertThrows(IllegalArgumentException.class,
                        () -> refundService.recordRefund(
                                1L, request(new BigDecimal("100")),
                                "owner@test.com")).getMessage());
    }

    @Test
    void recordRefundShouldRejectMissingConfirmedVersion() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));
        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(confirmedBill()));
        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        1L, BillVersion.VersionStatus.CONFIRMED))
                .thenReturn(Optional.empty());

        assertEquals("Confirmed bill version not found.",
                assertThrows(IllegalArgumentException.class,
                        () -> refundService.recordRefund(
                                1L, request(new BigDecimal("100")),
                                "owner@test.com")).getMessage());
    }

    @Test
    void recordRefundShouldRejectZeroAmount() {
        BillVersion version = new BillVersion();
        version.setGrandTotal(new BigDecimal("300"));

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));
        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(confirmedBill()));
        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        1L, BillVersion.VersionStatus.CONFIRMED))
                .thenReturn(Optional.of(version));
        when(paymentAllocationRepository.calculateTotalAllocatedForBill(1L))
                .thenReturn(new BigDecimal("500"));
        when(refundRepository.calculateReservedRefundAmount(eq(1L), anyList()))
                .thenReturn(BigDecimal.ZERO);

        assertEquals("Refund amount must be greater than zero.",
                assertThrows(IllegalArgumentException.class,
                        () -> refundService.recordRefund(
                                1L, request(BigDecimal.ZERO),
                                "owner@test.com")).getMessage());
    }

    @Test
    void recordRefundShouldRejectAmountAboveRefundableBalance() {
        BillVersion version = new BillVersion();
        version.setGrandTotal(new BigDecimal("300"));

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));
        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(confirmedBill()));
        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        1L, BillVersion.VersionStatus.CONFIRMED))
                .thenReturn(Optional.of(version));
        when(paymentAllocationRepository.calculateTotalAllocatedForBill(1L))
                .thenReturn(new BigDecimal("500"));
        when(refundRepository.calculateReservedRefundAmount(eq(1L), anyList()))
                .thenReturn(new BigDecimal("100"));

        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> refundService.recordRefund(
                        1L, request(new BigDecimal("101")),
                        "owner@test.com"))
                .getMessage().contains("Available amount: 100"));
    }
}
