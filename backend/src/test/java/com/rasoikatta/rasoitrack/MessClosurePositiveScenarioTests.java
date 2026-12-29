
package com.rasoikatta.rasoitrack;

import com.rasoikatta.rasoitrack.entity.*;
import com.rasoikatta.rasoitrack.repository.*;
import com.rasoikatta.rasoitrack.service.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessClosurePositiveScenarioTests {

    @Mock
    private MessClosureRepository closureRepository;

    @Mock
    private MessClosureDeductionRepository deductionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CustomerMembershipRepository membershipRepository;

    @Mock
    private MonthlyBillRepository monthlyBillRepository;

    @Mock
    private BillVersionRepository billVersionRepository;

    @Mock
    private BillItemRepository billItemRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private BrevoEmailService brevoEmailService;

    @InjectMocks
    private MessClosureService service;

    private User customer() {
        User customer = new User();
        customer.setUserId(20L);
        customer.setFullName("Test Customer");
        customer.setEmail("customer@test.com");
        customer.setRole(User.Role.CUSTOMER);
        customer.setAccountStatus(User.AccountStatus.ACTIVE);
        return customer;
    }

    private MessClosure closure() {
        MessClosure closure = new MessClosure();
        ReflectionTestUtils.setField(closure, "messClosureId", 10L);
        closure.setStartDate(LocalDate.of(2026, 12, 20));
        closure.setEndDate(LocalDate.of(2026, 12, 20));
        closure.setReason("Maintenance");
        closure.setClosureStatus(MessClosure.ClosureStatus.ACTIVE);
        return closure;
    }

    private MessClosureDeduction pendingRow() {
        MessClosureDeduction row = new MessClosureDeduction();
        ReflectionTestUtils.setField(row, "closureDeductionId", 501L);
        row.setMessClosure(closure());
        row.setCustomer(customer());
        row.setClosureDate(LocalDate.of(2026, 12, 20));
        row.setDeductionAmount(BigDecimal.ZERO);
        row.setDeductionStatus(
                MessClosureDeduction.DeductionStatus.PENDING);
        return row;
    }

    private MonthlyBill monthlyBill() {
        MonthlyBill bill = new MonthlyBill();
        ReflectionTestUtils.setField(bill, "billId", 101L);
        bill.setCustomer(customer());
        bill.setBillType(MonthlyBill.BillType.MONTHLY);
        bill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);
        bill.setBillingStartDate(LocalDate.of(2026, 12, 1));
        bill.setBillingEndDate(LocalDate.of(2026, 12, 30));
        bill.setMonthlyFee(new BigDecimal("3000.00"));
        return bill;
    }

    private BillVersion draftVersion() {
        BillVersion version = new BillVersion();
        ReflectionTestUtils.setField(version, "versionId", 201L);
        version.setVersionStatus(BillVersion.VersionStatus.DRAFT);
        version.setTotalBeforeDeductions(new BigDecimal("3000.00"));
        version.setTotalDeductions(BigDecimal.ZERO);
        version.setGrandTotal(new BigDecimal("3000.00"));
        return version;
    }

    private void stubBillAndDraft(
            MessClosureDeduction row,
            MonthlyBill bill,
            BillVersion version) {

        when(monthlyBillRepository
                .findAllByCustomer_UserIdOrderByBillingStartDateDesc(20L))
                .thenReturn(List.of(bill));

        when(billVersionRepository
                .findAllByMonthlyBill_BillIdOrderByVersionNumberDesc(101L))
                .thenReturn(List.of(version));

        when(billItemRepository
                .calculateTotalSharedAbsenceAndClosureDeductions(
                        201L,
                        BillItem.ItemType.ABSENCE_DEDUCTION,
                        BillItem.ItemType.MESS_CLOSURE_DEDUCTION))
                .thenReturn(BigDecimal.ZERO);
    }

    @Test
    void shouldApplyFullDayDeductionToDraftBill() {
        MessClosureDeduction row = pendingRow();
        MonthlyBill bill = monthlyBill();
        BillVersion version = draftVersion();

        when(deductionRepository
                .findAllByCustomer_UserIdAndDeductionStatusOrderByClosureDateAsc(
                        20L,
                        MessClosureDeduction.DeductionStatus.PENDING))
                .thenReturn(List.of(row));

        stubBillAndDraft(row, bill, version);

        int applied = service.processPendingForCustomer(20L);

        assertEquals(1, applied);
        assertEquals(
                MessClosureDeduction.DeductionStatus.APPLIED,
                row.getDeductionStatus());

        // ₹3,000 / 30 billing days = ₹100 deduction.
        assertEquals(
                new BigDecimal("100.00"),
                row.getDeductionAmount());

        assertEquals(
                new BigDecimal("100.00"),
                version.getTotalDeductions());

        assertEquals(
                new BigDecimal("2900.00"),
                version.getGrandTotal());

        verify(billItemRepository).saveAndFlush(argThat(item ->
                item.getItemType() == BillItem.ItemType.MESS_CLOSURE_DEDUCTION
                        && item.getTotalAmount().compareTo(
                                new BigDecimal("-100.00")) == 0
                        && "MESS_CLOSURE_DEDUCTION".equals(
                                item.getSourceType())
                        && Long.valueOf(501L).equals(item.getSourceId())));

        verify(billVersionRepository).save(version);
        verify(notificationService).createNotification(
                eq(20L),
                eq("Mess closure deduction"),
                anyString(),
                eq(Notification.NotificationType.BILL),
                eq("MESS_CLOSURE"),
                eq(10L));
        verify(brevoEmailService).sendTextEmail(
                eq("customer@test.com"),
                eq("Test Customer"),
                eq("Mess closure deduction"),
                anyString());
    }

    @Test
    void shouldNotApplySameDeductionTwice() {
        MessClosureDeduction row = pendingRow();
        MonthlyBill bill = monthlyBill();
        BillVersion version = draftVersion();

        when(deductionRepository
                .findAllByCustomer_UserIdAndDeductionStatusOrderByClosureDateAsc(
                        20L,
                        MessClosureDeduction.DeductionStatus.PENDING))
                .thenReturn(List.of(row));

        stubBillAndDraft(row, bill, version);

        assertEquals(1, service.processPendingForCustomer(20L));

        // Simulate another processing attempt for the same row.
        assertEquals(0, service.processPendingForCustomer(20L));

        assertEquals(
                MessClosureDeduction.DeductionStatus.APPLIED,
                row.getDeductionStatus());

        assertEquals(
                new BigDecimal("100.00"),
                version.getTotalDeductions());

        verify(billItemRepository, times(1))
                .saveAndFlush(any(BillItem.class));
    }

    @Test
    void shouldKeepDeductionPendingWhenOnlyConfirmedVersionExists() {
        MessClosureDeduction row = pendingRow();
        MonthlyBill bill = monthlyBill();

        BillVersion confirmedVersion = draftVersion();
        confirmedVersion.setVersionStatus(
                BillVersion.VersionStatus.CONFIRMED);

        when(deductionRepository
                .findAllByCustomer_UserIdAndDeductionStatusOrderByClosureDateAsc(
                        20L,
                        MessClosureDeduction.DeductionStatus.PENDING))
                .thenReturn(List.of(row));

        when(monthlyBillRepository
                .findAllByCustomer_UserIdOrderByBillingStartDateDesc(20L))
                .thenReturn(List.of(bill));

        when(billVersionRepository
                .findAllByMonthlyBill_BillIdOrderByVersionNumberDesc(101L))
                .thenReturn(List.of(confirmedVersion));

        int applied = service.processPendingForCustomer(20L);

        assertEquals(0, applied);
        assertEquals(
                MessClosureDeduction.DeductionStatus.PENDING,
                row.getDeductionStatus());

        // A confirmed bill must never be changed.
        assertEquals(BigDecimal.ZERO, confirmedVersion.getTotalDeductions());
        assertEquals(
                new BigDecimal("3000.00"),
                confirmedVersion.getGrandTotal());

        verify(billItemRepository, never())
                .saveAndFlush(any(BillItem.class));
        verify(billVersionRepository, never()).save(any());
    }

    @Test
    void shouldReverseAppliedDeductionWhenClosureIsCancelled() {
        User owner = new User();
        owner.setUserId(10L);
        owner.setEmail("owner@test.com");
        owner.setRole(User.Role.OWNER);
        owner.setAccountStatus(User.AccountStatus.ACTIVE);

        MessClosure closure = closure();
        MessClosureDeduction row = pendingRow();

        BillVersion version = draftVersion();
        version.setTotalDeductions(new BigDecimal("100.00"));
        version.setGrandTotal(new BigDecimal("2900.00"));

        row.setDeductionStatus(
                MessClosureDeduction.DeductionStatus.APPLIED);
        row.setDeductionAmount(new BigDecimal("100.00"));
        row.setBillVersion(version);

        BillItem item = new BillItem();
        item.setItemType(BillItem.ItemType.MESS_CLOSURE_DEDUCTION);
        item.setTotalAmount(new BigDecimal("-100.00"));

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner));

        when(closureRepository.findById(10L))
                .thenReturn(Optional.of(closure));

        when(deductionRepository
                .findAllByMessClosure_MessClosureId(10L))
                .thenReturn(List.of(row));

        when(billItemRepository.findBySourceTypeAndSourceId(
                "MESS_CLOSURE_DEDUCTION", 501L))
                .thenReturn(Optional.of(item));

        var result = service.cancelClosure(10L, "owner@test.com");

        assertEquals("CANCELLED", result.get("status"));
        assertEquals(
                MessClosure.ClosureStatus.CANCELLED,
                closure.getClosureStatus());

        assertEquals(
                MessClosureDeduction.DeductionStatus.CANCELLED,
                row.getDeductionStatus());

        assertEquals(
        0,
        version.getTotalDeductions().compareTo(BigDecimal.ZERO));
        assertEquals(
                new BigDecimal("3000.00"),
                version.getGrandTotal());

        verify(billItemRepository).delete(item);
        verify(billVersionRepository).save(version);
        verify(closureRepository).save(closure);
        verify(deductionRepository).save(row);
    }

    @Test
    void shouldNeverCancelClosureWhenDeductionIsInConfirmedVersion() {
        User owner = new User();
        owner.setUserId(10L);
        owner.setEmail("owner@test.com");
        owner.setRole(User.Role.OWNER);
        owner.setAccountStatus(User.AccountStatus.ACTIVE);

        MessClosure closure = closure();
        MessClosureDeduction row = pendingRow();

        BillVersion version = draftVersion();
        version.setVersionStatus(
                BillVersion.VersionStatus.CONFIRMED);

        row.setDeductionStatus(
                MessClosureDeduction.DeductionStatus.APPLIED);
        row.setDeductionAmount(new BigDecimal("100.00"));
        row.setBillVersion(version);

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner));

        when(closureRepository.findById(10L))
                .thenReturn(Optional.of(closure));

        when(deductionRepository
                .findAllByMessClosure_MessClosureId(10L))
                .thenReturn(List.of(row));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.cancelClosure(10L, "owner@test.com"));

        assertTrue(exception.getMessage().contains(
                "Confirmed bills are never changed"));

        assertEquals(
                MessClosure.ClosureStatus.ACTIVE,
                closure.getClosureStatus());

        assertEquals(
                MessClosureDeduction.DeductionStatus.APPLIED,
                row.getDeductionStatus());

        verify(billItemRepository, never()).delete(any());
        verify(billVersionRepository, never()).save(any());
        verify(closureRepository, never()).save(any());
    }
}
