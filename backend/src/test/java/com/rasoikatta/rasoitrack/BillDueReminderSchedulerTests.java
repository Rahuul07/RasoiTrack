
package com.rasoikatta.rasoitrack;

import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.Notification;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.event.EmailRequestedEvent;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.NotificationRepository;
import com.rasoikatta.rasoitrack.repository.PaymentAllocationRepository;
import com.rasoikatta.rasoitrack.service.BillDueReminderScheduler;
import com.rasoikatta.rasoitrack.service.NotificationService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillDueReminderSchedulerTests {

    @Mock
    private MonthlyBillRepository monthlyBillRepository;

    @Mock
    private BillVersionRepository billVersionRepository;

    @Mock
    private PaymentAllocationRepository allocationRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private BillDueReminderScheduler scheduler;

    private User activeCustomer() {
        User customer = new User();
        customer.setUserId(20L);
        customer.setFullName("Test Customer");
        customer.setEmail("customer@test.com");
        customer.setRole(User.Role.CUSTOMER);
        customer.setAccountStatus(User.AccountStatus.ACTIVE);
        return customer;
    }

    private MonthlyBill monthlyBill(LocalDate dueDate) {
        MonthlyBill bill = new MonthlyBill();

        ReflectionTestUtils.setField(bill, "billId", 101L);

        bill.setCustomer(activeCustomer());
        bill.setBillType(MonthlyBill.BillType.MONTHLY);
        bill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);
        bill.setPaymentStatus(MonthlyBill.PaymentStatus.PARTIAL);
        bill.setDueDate(dueDate);

        return bill;
    }

    private BillVersion confirmedVersion(BigDecimal grandTotal) {
        BillVersion version = new BillVersion();
        version.setVersionStatus(BillVersion.VersionStatus.CONFIRMED);
        version.setGrandTotal(grandTotal);
        return version;
    }

    private void stubBillForReminder(
            MonthlyBill bill,
            BigDecimal grandTotal,
            BigDecimal totalPaid
    ) {
        when(notificationRepository
                .existsByRecipientUser_UserIdAndRelatedEntityTypeAndRelatedEntityId(
                        20L,
                        bill.getDueDate().isAfter(LocalDate.now())
                                ? "BILL_DUE_BEFORE"
                                : "BILL_DUE_AFTER",
                        101L))
                .thenReturn(false);

        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        101L,
                        BillVersion.VersionStatus.CONFIRMED))
                .thenReturn(Optional.of(confirmedVersion(grandTotal)));

        when(allocationRepository.calculateTotalAllocatedForBill(101L))
                .thenReturn(totalPaid);
    }

    @Test
    void shouldSendReminderOneDayBeforeDueDate() {
        LocalDate dueDate = LocalDate.now().plusDays(1);
        MonthlyBill bill = monthlyBill(dueDate);

        when(monthlyBillRepository
                .findAllByBillTypeAndBillStatusAndPaymentStatusInAndDueDate(
                        MonthlyBill.BillType.MONTHLY,
                        MonthlyBill.BillStatus.CONFIRMED,
                        List.of(
                                MonthlyBill.PaymentStatus.PENDING,
                                MonthlyBill.PaymentStatus.PARTIAL),
                        dueDate))
                .thenReturn(List.of(bill));

        stubBillForReminder(
                bill,
                new BigDecimal("3000.00"),
                new BigDecimal("1000.00"));

        scheduler.sendDailyBillReminders();

        verify(notificationService).createNotification(
                eq(20L),
                eq("Your payment is due tomorrow"),
                contains("Amount left to pay: ₹2000.00"),
                eq(Notification.NotificationType.BILL),
                eq("BILL_DUE_BEFORE"),
                eq(101L));

        ArgumentCaptor<EmailRequestedEvent> captor =
                ArgumentCaptor.forClass(EmailRequestedEvent.class);

        verify(eventPublisher).publishEvent(captor.capture());

        EmailRequestedEvent event = captor.getValue();

        assertEquals("customer@test.com", event.recipientEmail());
        assertEquals("Test Customer", event.recipientName());
        assertEquals(
                "Payment due tomorrow - Rasoi Katta",
                event.subject());
        assertTrue(event.textContent().contains("Amount left to pay: ₹2000.00"));
    }

    
@Test
void shouldSendLatePaymentReminderOneDayAfterDueDate() {
    LocalDate today = LocalDate.now();
    LocalDate dueDate = today.minusDays(1);
    MonthlyBill bill = monthlyBill(dueDate);

    // Scheduler also checks tomorrow's bills during the same run.
    when(monthlyBillRepository
            .findAllByBillTypeAndBillStatusAndPaymentStatusInAndDueDate(
                    MonthlyBill.BillType.MONTHLY,
                    MonthlyBill.BillStatus.CONFIRMED,
                    List.of(
                            MonthlyBill.PaymentStatus.PENDING,
                            MonthlyBill.PaymentStatus.PARTIAL),
                    today.plusDays(1)))
            .thenReturn(List.of());

    // Return the bill that became late yesterday.
    when(monthlyBillRepository
            .findAllByBillTypeAndBillStatusAndPaymentStatusInAndDueDate(
                    MonthlyBill.BillType.MONTHLY,
                    MonthlyBill.BillStatus.CONFIRMED,
                    List.of(
                            MonthlyBill.PaymentStatus.PENDING,
                            MonthlyBill.PaymentStatus.PARTIAL),
                    dueDate))
            .thenReturn(List.of(bill));

    stubBillForReminder(
            bill,
            new BigDecimal("3000.00"),
            new BigDecimal("1000.00"));

    scheduler.sendDailyBillReminders();

    verify(notificationService).createNotification(
            eq(20L),
            eq("Your payment is late"),
            contains("Amount left to pay: ₹2000.00"),
            eq(Notification.NotificationType.BILL),
            eq("BILL_DUE_AFTER"),
            eq(101L));

    ArgumentCaptor<EmailRequestedEvent> captor =
            ArgumentCaptor.forClass(EmailRequestedEvent.class);

    verify(eventPublisher).publishEvent(captor.capture());

    assertEquals(
            "Payment reminder - Rasoi Katta",
            captor.getValue().subject());
}


    @Test
    void shouldNotSendDuplicateReminder() {
        LocalDate dueDate = LocalDate.now().plusDays(1);
        MonthlyBill bill = monthlyBill(dueDate);

        when(monthlyBillRepository
                .findAllByBillTypeAndBillStatusAndPaymentStatusInAndDueDate(
                        MonthlyBill.BillType.MONTHLY,
                        MonthlyBill.BillStatus.CONFIRMED,
                        List.of(
                                MonthlyBill.PaymentStatus.PENDING,
                                MonthlyBill.PaymentStatus.PARTIAL),
                        dueDate))
                .thenReturn(List.of(bill));

        when(notificationRepository
                .existsByRecipientUser_UserIdAndRelatedEntityTypeAndRelatedEntityId(
                        20L, "BILL_DUE_BEFORE", 101L))
                .thenReturn(true);

        scheduler.sendDailyBillReminders();

        verifyNoInteractions(notificationService);
        verifyNoInteractions(eventPublisher);
        verifyNoInteractions(billVersionRepository);
        verifyNoInteractions(allocationRepository);
    }

    @Test
    void shouldSkipInactiveCustomer() {
        LocalDate dueDate = LocalDate.now().plusDays(1);
        MonthlyBill bill = monthlyBill(dueDate);
        bill.getCustomer().setAccountStatus(User.AccountStatus.INACTIVE);

        when(monthlyBillRepository
                .findAllByBillTypeAndBillStatusAndPaymentStatusInAndDueDate(
                        MonthlyBill.BillType.MONTHLY,
                        MonthlyBill.BillStatus.CONFIRMED,
                        List.of(
                                MonthlyBill.PaymentStatus.PENDING,
                                MonthlyBill.PaymentStatus.PARTIAL),
                        dueDate))
                .thenReturn(List.of(bill));

        scheduler.sendDailyBillReminders();

        verifyNoInteractions(notificationRepository);
        verifyNoInteractions(notificationService);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void shouldSkipBillWithoutConfirmedVersion() {
        LocalDate dueDate = LocalDate.now().plusDays(1);
        MonthlyBill bill = monthlyBill(dueDate);

        when(monthlyBillRepository
                .findAllByBillTypeAndBillStatusAndPaymentStatusInAndDueDate(
                        MonthlyBill.BillType.MONTHLY,
                        MonthlyBill.BillStatus.CONFIRMED,
                        List.of(
                                MonthlyBill.PaymentStatus.PENDING,
                                MonthlyBill.PaymentStatus.PARTIAL),
                        dueDate))
                .thenReturn(List.of(bill));

        when(notificationRepository
                .existsByRecipientUser_UserIdAndRelatedEntityTypeAndRelatedEntityId(
                        20L, "BILL_DUE_BEFORE", 101L))
                .thenReturn(false);

        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        101L,
                        BillVersion.VersionStatus.CONFIRMED))
                .thenReturn(Optional.empty());

        scheduler.sendDailyBillReminders();

        verifyNoInteractions(notificationService);
        verifyNoInteractions(eventPublisher);
        verifyNoInteractions(allocationRepository);
    }

    @Test
    void shouldSkipFullyPaidBillEvenIfBillStatusIsNotUpdated() {
        LocalDate dueDate = LocalDate.now().plusDays(1);
        MonthlyBill bill = monthlyBill(dueDate);

        when(monthlyBillRepository
                .findAllByBillTypeAndBillStatusAndPaymentStatusInAndDueDate(
                        MonthlyBill.BillType.MONTHLY,
                        MonthlyBill.BillStatus.CONFIRMED,
                        List.of(
                                MonthlyBill.PaymentStatus.PENDING,
                                MonthlyBill.PaymentStatus.PARTIAL),
                        dueDate))
                .thenReturn(List.of(bill));

        stubBillForReminder(
                bill,
                new BigDecimal("3000.00"),
                new BigDecimal("3000.00"));

        scheduler.sendDailyBillReminders();

        verifyNoInteractions(notificationService);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void shouldTreatNullAllocatedAmountAsZero() {
        LocalDate dueDate = LocalDate.now().plusDays(1);
        MonthlyBill bill = monthlyBill(dueDate);

        when(monthlyBillRepository
                .findAllByBillTypeAndBillStatusAndPaymentStatusInAndDueDate(
                        MonthlyBill.BillType.MONTHLY,
                        MonthlyBill.BillStatus.CONFIRMED,
                        List.of(
                                MonthlyBill.PaymentStatus.PENDING,
                                MonthlyBill.PaymentStatus.PARTIAL),
                        dueDate))
                .thenReturn(List.of(bill));

        when(notificationRepository
                .existsByRecipientUser_UserIdAndRelatedEntityTypeAndRelatedEntityId(
                        20L, "BILL_DUE_BEFORE", 101L))
                .thenReturn(false);

        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        101L,
                        BillVersion.VersionStatus.CONFIRMED))
                .thenReturn(Optional.of(
                        confirmedVersion(new BigDecimal("3000.00"))));

        when(allocationRepository.calculateTotalAllocatedForBill(101L))
                .thenReturn(null);

        scheduler.sendDailyBillReminders();

        verify(notificationService).createNotification(
                eq(20L),
                eq("Your payment is due tomorrow"),
                contains("Amount left to pay: ₹3000.00"),
                eq(Notification.NotificationType.BILL),
                eq("BILL_DUE_BEFORE"),
                eq(101L));

        verify(eventPublisher).publishEvent(any(EmailRequestedEvent.class));
    }

    @Test
    void shouldDoNothingWhenThereAreNoEligibleBills() {
        scheduler.sendDailyBillReminders();

        verifyNoInteractions(
                billVersionRepository,
                allocationRepository,
                notificationRepository,
                notificationService,
                eventPublisher);
    }
}
