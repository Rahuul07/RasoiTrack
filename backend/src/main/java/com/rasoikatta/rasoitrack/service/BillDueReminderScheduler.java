
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.Notification;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.event.EmailRequestedEvent;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.NotificationRepository;
import com.rasoikatta.rasoitrack.repository.PaymentAllocationRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class BillDueReminderScheduler {

    private static final String BEFORE_DUE = "BILL_DUE_BEFORE";
    private static final String AFTER_DUE = "BILL_DUE_AFTER";

    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final PaymentAllocationRepository allocationRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;

    public BillDueReminderScheduler(
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            PaymentAllocationRepository allocationRepository,
            NotificationRepository notificationRepository,
            NotificationService notificationService,
            ApplicationEventPublisher eventPublisher) {

        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.allocationRepository = allocationRepository;
        this.notificationRepository = notificationRepository;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
    }

    @Scheduled(
            cron = "0 0 9 * * *",
            zone = "Asia/Kolkata"
    )
    @Transactional
    public void sendDailyBillReminders() {

        LocalDate today = LocalDate.now();

        // One reminder on the day before the due date.
        processBillsDueOn(
                today.plusDays(1),
                BEFORE_DUE,
                false
        );

        // One reminder on the day after the due date,
        // but only if the bill is still not fully paid.
        processBillsDueOn(
                today.minusDays(1),
                AFTER_DUE,
                true
        );
    }

    private void processBillsDueOn(
            LocalDate dueDate,
            String reminderType,
            boolean afterDueDate) {

        List<MonthlyBill> bills =
                monthlyBillRepository
                        .findAllByBillTypeAndBillStatusAndPaymentStatusInAndDueDate(
                                MonthlyBill.BillType.MONTHLY,
                                MonthlyBill.BillStatus.CONFIRMED,
                                List.of(
                                        MonthlyBill.PaymentStatus.PENDING,
                                        MonthlyBill.PaymentStatus.PARTIAL
                                ),
                                dueDate
                        );

        for (MonthlyBill bill : bills) {

            User customer = bill.getCustomer();

            if (customer == null
                    || customer.getAccountStatus() != User.AccountStatus.ACTIVE) {
                continue;
            }

            boolean alreadySent =
                    notificationRepository
                            .existsByRecipientUser_UserIdAndRelatedEntityTypeAndRelatedEntityId(
                                    customer.getUserId(),
                                    reminderType,
                                    bill.getBillId()
                            );

            if (alreadySent) {
                continue;
            }

            BillVersion confirmedVersion =
                    billVersionRepository
                            .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                                    bill.getBillId(),
                                    BillVersion.VersionStatus.CONFIRMED
                            )
                            .orElse(null);

            if (confirmedVersion == null
                    || confirmedVersion.getGrandTotal() == null) {
                continue;
            }

            BigDecimal totalPaid =
                    allocationRepository.calculateTotalAllocatedForBill(
                            bill.getBillId()
                    );

            if (totalPaid == null) {
                totalPaid = BigDecimal.ZERO;
            }

            BigDecimal amountLeft =
                    confirmedVersion.getGrandTotal().subtract(totalPaid);

            if (amountLeft.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            String title;
            String message;
            String subject;
            String emailBody;

            if (afterDueDate) {

                title = "Your payment is late";

                message = "Payment for Bill #" + bill.getBillId()
                        + " was due on " + dueDate
                        + ". Amount left to pay: ₹" + amountLeft + ".";

                subject = "Payment reminder - Rasoi Katta";

                emailBody = "Hello " + customer.getFullName() + ",\n\n"
                        + "The payment due date for your Rasoi Katta bill has passed.\n\n"
                        + "Bill number: " + bill.getBillId() + "\n"
                        + "Payment due date: " + dueDate + "\n"
                        + "Amount left to pay: ₹" + amountLeft + "\n\n"
                        + "Please contact the Owner to record your payment.\n\n"
                        + "Regards,\nRasoi Katta";

            } else {

                title = "Your payment is due tomorrow";

                message = "Payment for Bill #" + bill.getBillId()
                        + " is due tomorrow, " + dueDate
                        + ". Amount left to pay: ₹" + amountLeft + ".";

                subject = "Payment due tomorrow - Rasoi Katta";

                emailBody = "Hello " + customer.getFullName() + ",\n\n"
                        + "This is a friendly reminder that your Rasoi Katta bill payment is due tomorrow.\n\n"
                        + "Bill number: " + bill.getBillId() + "\n"
                        + "Payment due date: " + dueDate + "\n"
                        + "Amount left to pay: ₹" + amountLeft + "\n\n"
                        + "Please contact the Owner to record your payment.\n\n"
                        + "Regards,\nRasoi Katta";
            }

            // Save the in-app notification first.
            // Its related entity fields also prevent duplicate reminders.
            notificationService.createNotification(
                    customer.getUserId(),
                    title,
                    message,
                    Notification.NotificationType.BILL,
                    reminderType,
                    bill.getBillId()
            );

            // Email is sent by the existing AFTER_COMMIT listener.
            eventPublisher.publishEvent(new EmailRequestedEvent(
                    customer.getEmail(),
                    customer.getFullName(),
                    subject,
                    emailBody
            ));
        }
    }
}
