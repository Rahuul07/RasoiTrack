
package com.rasoikatta.rasoitrack;

import com.rasoikatta.rasoitrack.dto.RecordRefundRequest;
import com.rasoikatta.rasoitrack.dto.RefundResponse;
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
import static org.mockito.ArgumentMatchers.*;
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
        owner.setFullName("Test Owner");
        owner.setRole(User.Role.OWNER);
        owner.setAccountStatus(User.AccountStatus.ACTIVE);
        return owner;
    }

    private User customer() {
        User customer = new User();
        customer.setUserId(20L);
        customer.setEmail("customer@test.com");
        customer.setFullName("Test Customer");
        customer.setRole(User.Role.CUSTOMER);
        customer.setAccountStatus(User.AccountStatus.ACTIVE);
        return customer;
    }

   
private MonthlyBill confirmedBill() {
    MonthlyBill bill = new MonthlyBill();

    org.springframework.test.util.ReflectionTestUtils
            .setField(bill, "billId", 1L);

    bill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);
    bill.setCustomer(customer());

    return bill;
}


    private RecordRefundRequest request(BigDecimal amount) {
        RecordRefundRequest request = new RecordRefundRequest();
        request.setRefundAmount(amount);
        request.setRefundMethod(Refund.RefundMethod.CASH);
        request.setReason("Refund test");
        return request;
    }

    private void stubValidRefundCalculation(
            BigDecimal grandTotal,
            BigDecimal allocated,
            BigDecimal reserved
    ) {
        BillVersion version = new BillVersion();
        version.setGrandTotal(grandTotal);

        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        1L, BillVersion.VersionStatus.CONFIRMED))
                .thenReturn(Optional.of(version));

        when(paymentAllocationRepository.calculateTotalAllocatedForBill(1L))
                .thenReturn(allocated);

        when(refundRepository.calculateReservedRefundAmount(
                eq(1L), anyList()))
                .thenReturn(reserved);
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
    void recordRefundShouldRejectNonOwnerAccount() {
        User customer = customer();

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(customer));

        assertThrows(IllegalArgumentException.class,
                () -> refundService.recordRefund(
                        1L, request(new BigDecimal("100")),
                        "owner@test.com"));

        verifyNoInteractions(monthlyBillRepository);
    }

    @Test
    void recordRefundShouldRejectInactiveOwner() {
        User owner = owner();
        owner.setAccountStatus(User.AccountStatus.INACTIVE);

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner));

        assertThrows(IllegalArgumentException.class,
                () -> refundService.recordRefund(
                        1L, request(new BigDecimal("100")),
                        "owner@test.com"));

        verifyNoInteractions(monthlyBillRepository);
    }

    @Test
    void recordRefundShouldRejectMissingBill() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        when(monthlyBillRepository.findByIdForUpdate(1L))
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

        when(monthlyBillRepository.findByIdForUpdate(1L))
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

        when(monthlyBillRepository.findByIdForUpdate(1L))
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
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        when(monthlyBillRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(confirmedBill()));

        stubValidRefundCalculation(
                new BigDecimal("300"),
                new BigDecimal("500"),
                BigDecimal.ZERO);

        assertEquals("Refund amount must be greater than zero.",
                assertThrows(IllegalArgumentException.class,
                        () -> refundService.recordRefund(
                                1L, request(BigDecimal.ZERO),
                                "owner@test.com")).getMessage());
    }

    @Test
    void recordRefundShouldRejectAmountAboveRefundableBalance() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        when(monthlyBillRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(confirmedBill()));

        stubValidRefundCalculation(
                new BigDecimal("300"),
                new BigDecimal("500"),
                new BigDecimal("100"));

        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> refundService.recordRefund(
                        1L, request(new BigDecimal("101")),
                        "owner@test.com"))
                .getMessage().contains("Available amount: 100"));
    }

    @Test
    void recordRefundShouldCreatePendingRefundWithinAvailableBalance() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        when(monthlyBillRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(confirmedBill()));

        // ₹500 allocated - ₹300 bill total - ₹100 already reserved = ₹100.
        stubValidRefundCalculation(
                new BigDecimal("300"),
                new BigDecimal("500"),
                new BigDecimal("100"));

        when(refundRepository.save(any(Refund.class)))
                .thenAnswer(invocation -> {
                    Refund refund = invocation.getArgument(0);
                    refund.setRefundId(77L);
                    return refund;
                });

        RefundResponse response = refundService.recordRefund(
                1L,
                request(new BigDecimal("100")),
                "owner@test.com");

        assertEquals(77L, response.getRefundId());
        assertEquals(1L, response.getBillId());
        assertEquals(Refund.RefundStatus.PENDING, response.getRefundStatus());
        assertEquals(0, response.getRefundAmount()
                .compareTo(new BigDecimal("100")));

        verify(refundRepository).save(argThat(refund ->
                refund.getRefundStatus() == Refund.RefundStatus.PENDING
                        && refund.getProcessedBy().getUserId().equals(10L)
                        && "Refund test".equals(refund.getReason())));
    }

    private Refund pendingRefund() {
        Refund refund = new Refund();
        refund.setRefundId(77L);
        refund.setCustomer(customer());

        MonthlyBill bill = confirmedBill();
        bill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);
        refund.setBill(bill);

        refund.setRefundAmount(new BigDecimal("100"));
        refund.setRefundMethod(Refund.RefundMethod.CASH);
        refund.setRefundStatus(Refund.RefundStatus.PENDING);
        refund.setReason("Refund test");

        return refund;
    }

    @Test
    void updateRefundStatusShouldCompletePendingRefundAndNotifyCustomer() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        Refund refund = pendingRefund();

        when(refundRepository.findByIdForUpdate(77L))
                .thenReturn(Optional.of(refund));

        when(refundRepository.save(any(Refund.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RefundResponse response = refundService.updateRefundStatus(
                77L,
                Refund.RefundStatus.COMPLETED,
                "owner@test.com");

        assertEquals(Refund.RefundStatus.COMPLETED, response.getRefundStatus());
        assertNotNull(response.getRefundDate());
        assertEquals(10L, response.getProcessedBy());

        verify(notificationService).createNotification(
                eq(20L),
                eq("Refund completed"),
                contains("has been completed"),
                eq(Notification.NotificationType.REFUND),
                eq("REFUND"),
                eq(77L));

        verify(eventPublisher).publishEvent(any(Object.class));
    }

    @Test
    void updateRefundStatusShouldCancelPendingRefund() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        Refund refund = pendingRefund();

        when(refundRepository.findByIdForUpdate(77L))
                .thenReturn(Optional.of(refund));

        when(refundRepository.save(any(Refund.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RefundResponse response = refundService.updateRefundStatus(
                77L,
                Refund.RefundStatus.CANCELLED,
                "owner@test.com");

        assertEquals(Refund.RefundStatus.CANCELLED, response.getRefundStatus());
        assertNotNull(response.getRefundDate());

        verify(notificationService).createNotification(
                eq(20L),
                eq("Refund cancelled"),
                contains("has been cancelled"),
                eq(Notification.NotificationType.REFUND),
                eq("REFUND"),
                eq(77L));
    }

    @Test
    void updateRefundStatusShouldRejectNonOwnerAccount() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(customer()));

        assertThrows(IllegalArgumentException.class,
                () -> refundService.updateRefundStatus(
                        77L,
                        Refund.RefundStatus.COMPLETED,
                        "owner@test.com"));

        verifyNoInteractions(refundRepository);
    }

    @Test
    void updateRefundStatusShouldRejectMissingRefund() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        when(refundRepository.findByIdForUpdate(77L))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> refundService.updateRefundStatus(
                        77L,
                        Refund.RefundStatus.COMPLETED,
                        "owner@test.com"));
    }

    @Test
    void updateRefundStatusShouldRejectAlreadyProcessedRefund() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        Refund refund = pendingRefund();
        refund.setRefundStatus(Refund.RefundStatus.COMPLETED);

        when(refundRepository.findByIdForUpdate(77L))
                .thenReturn(Optional.of(refund));

        assertThrows(IllegalArgumentException.class,
                () -> refundService.updateRefundStatus(
                        77L,
                        Refund.RefundStatus.CANCELLED,
                        "owner@test.com"));

        verify(refundRepository, never()).save(any());
    }

    @Test
    void updateRefundStatusShouldRejectPendingAsTargetStatus() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        when(refundRepository.findByIdForUpdate(77L))
                .thenReturn(Optional.of(pendingRefund()));

        assertThrows(IllegalArgumentException.class,
                () -> refundService.updateRefundStatus(
                        77L,
                        Refund.RefundStatus.PENDING,
                        "owner@test.com"));

        verify(refundRepository, never()).save(any());
    }
}
