package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.CreateMessClosureRequest;
import com.rasoikatta.rasoitrack.entity.*;
import com.rasoikatta.rasoitrack.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class MessClosureService {

    private static final String SOURCE_TYPE = "MESS_CLOSURE_DEDUCTION";
    private static final ZoneId INDIA_ZONE = ZoneId.of("Asia/Kolkata");

    private final MessClosureRepository closureRepository;
    private final MessClosureDeductionRepository deductionRepository;
    private final UserRepository userRepository;
    private final CustomerMembershipRepository membershipRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final BillItemRepository billItemRepository;
    private final NotificationService notificationService;
    private final BrevoEmailService brevoEmailService;

    public MessClosureService(
            MessClosureRepository closureRepository,
            MessClosureDeductionRepository deductionRepository,
            UserRepository userRepository,
            CustomerMembershipRepository membershipRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            BillItemRepository billItemRepository,
            NotificationService notificationService,
            BrevoEmailService brevoEmailService) {
        this.closureRepository = closureRepository;
        this.deductionRepository = deductionRepository;
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.billItemRepository = billItemRepository;
        this.notificationService = notificationService;
        this.brevoEmailService = brevoEmailService;
    }

    @Transactional
    public Map<String, Object> createClosure(
            CreateMessClosureRequest request, String ownerEmail) {
        User owner = validateOwner(ownerEmail);

        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new IllegalArgumentException("Closure end date cannot be before start date.");
        }

        long closureDays = ChronoUnit.DAYS.between(request.getStartDate(), request.getEndDate()) + 1;
        if (closureDays > 31) {
            throw new IllegalArgumentException("A single mess closure request cannot exceed 31 days.");
        }

        List<MessClosure> activeClosures =
                closureRepository.findAllByClosureStatusOrderByStartDateAsc(
                        MessClosure.ClosureStatus.ACTIVE);
        boolean overlap = activeClosures.stream().anyMatch(existing ->
                !request.getStartDate().isAfter(existing.getEndDate())
                        && !request.getEndDate().isBefore(existing.getStartDate()));
        if (overlap) {
            throw new IllegalArgumentException(
                    "These dates overlap an existing active mess closure. Check the closure list first.");
        }

        MessClosure closure = new MessClosure();
        closure.setStartDate(request.getStartDate());
        closure.setEndDate(request.getEndDate());
        closure.setReason(request.getReason().trim());
        closure.setCreatedBy(owner);
        closure = closureRepository.saveAndFlush(closure);

        List<User> customers = userRepository.findAllByRole(User.Role.CUSTOMER);

        List<MessClosureDeduction> createdRows = new ArrayList<>();
        for (LocalDate date = request.getStartDate();
             !date.isAfter(request.getEndDate()); date = date.plusDays(1)) {

            final LocalDate closureDate = date;
            for (User customer : customers) {
                boolean membershipCoversDate =
                        membershipRepository
                                .findAllByCustomer_UserIdOrderByJoiningDateDesc(customer.getUserId())
                                .stream()
                                .anyMatch(membership ->
                                        !membership.getJoiningDate().isAfter(closureDate)
                                                && (membership.getLeavingDate() == null
                                                || !membership.getLeavingDate().isBefore(closureDate)));

                if (!membershipCoversDate) {
                    continue;
                }

                MessClosureDeduction row = new MessClosureDeduction();
                row.setMessClosure(closure);
                row.setCustomer(customer);
                row.setClosureDate(closureDate);
                row.setDeductionAmount(BigDecimal.ZERO);
                row.setDeductionStatus(MessClosureDeduction.DeductionStatus.PENDING);
                createdRows.add(row);
            }
        }

        if (createdRows.isEmpty()) {
            throw new IllegalArgumentException(
                    "No active customer membership covers the selected closure date or dates.");
        }

        deductionRepository.saveAllAndFlush(createdRows);

        int applied = 0;
        int pending = 0;
        int notEligible = 0;
        for (MessClosureDeduction row : createdRows) {
            processOne(row);
            if (row.getDeductionStatus() == MessClosureDeduction.DeductionStatus.APPLIED) applied++;
            else if (row.getDeductionStatus() == MessClosureDeduction.DeductionStatus.NOT_ELIGIBLE) notEligible++;
            else if (row.getDeductionStatus() == MessClosureDeduction.DeductionStatus.PENDING) pending++;
        }

        return closureSummary(closure, createdRows, applied, pending, notEligible);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getClosures(String ownerEmail) {
        validateOwner(ownerEmail);
        List<Map<String, Object>> result = new ArrayList<>();
        for (MessClosure closure : closureRepository.findAllByOrderByStartDateDesc()) {
            List<MessClosureDeduction> rows =
                    deductionRepository.findAllByMessClosure_MessClosureId(closure.getMessClosureId());
            long applied = rows.stream().filter(r ->
                    r.getDeductionStatus() == MessClosureDeduction.DeductionStatus.APPLIED).count();
            long pending = rows.stream().filter(r ->
                    r.getDeductionStatus() == MessClosureDeduction.DeductionStatus.PENDING).count();
            long cancelled = rows.stream().filter(r ->
                    r.getDeductionStatus() == MessClosureDeduction.DeductionStatus.CANCELLED).count();

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("closureId", closure.getMessClosureId());
            item.put("startDate", closure.getStartDate());
            item.put("endDate", closure.getEndDate());
            item.put("reason", closure.getReason());
            item.put("status", closure.getClosureStatus().name());
            item.put("eligibleCustomerDays", rows.size());
            item.put("appliedCustomerDays", applied);
            item.put("pendingCustomerDays", pending);
            item.put("cancelledCustomerDays", cancelled);
            item.put("createdAt", closure.getCreatedAt());
            result.add(item);
        }
        return result;
    }

    @Transactional
    public Map<String, Object> processPending(String ownerEmail) {
        validateOwner(ownerEmail);
        List<MessClosureDeduction> pendingRows =
                deductionRepository.findAllByDeductionStatusOrderByClosureDateAsc(
                        MessClosureDeduction.DeductionStatus.PENDING);

        int applied = 0;
        int stillPending = 0;
        int notEligible = 0;
        for (MessClosureDeduction row : pendingRows) {
            if (row.getMessClosure().getClosureStatus() == MessClosure.ClosureStatus.CANCELLED) {
                row.setDeductionStatus(MessClosureDeduction.DeductionStatus.CANCELLED);
                deductionRepository.save(row);
                continue;
            }
            processOne(row);
            if (row.getDeductionStatus() == MessClosureDeduction.DeductionStatus.APPLIED) applied++;
            else if (row.getDeductionStatus() == MessClosureDeduction.DeductionStatus.PENDING) stillPending++;
            else if (row.getDeductionStatus() == MessClosureDeduction.DeductionStatus.NOT_ELIGIBLE) notEligible++;
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("processedRows", pendingRows.size());
        response.put("newlyAppliedRows", applied);
        response.put("stillPendingRows", stillPending);
        response.put("notEligibleRows", notEligible);
        return response;
    }

    @Transactional
    public int processPendingForCustomer(Long customerId) {
        List<MessClosureDeduction> pendingRows =
                deductionRepository
                        .findAllByCustomer_UserIdAndDeductionStatusOrderByClosureDateAsc(
                                customerId,
                                MessClosureDeduction.DeductionStatus.PENDING);
        int applied = 0;
        for (MessClosureDeduction row : pendingRows) {
            if (row.getMessClosure().getClosureStatus() != MessClosure.ClosureStatus.ACTIVE) {
                row.setDeductionStatus(MessClosureDeduction.DeductionStatus.CANCELLED);
                deductionRepository.save(row);
                continue;
            }
            MessClosureDeduction.DeductionStatus before = row.getDeductionStatus();
            processOne(row);
            if (before != row.getDeductionStatus()
                    && row.getDeductionStatus() == MessClosureDeduction.DeductionStatus.APPLIED) {
                applied++;
            }
        }
        return applied;
    }

    @Transactional
    public Map<String, Object> cancelClosure(Long closureId, String ownerEmail) {
        User owner = validateOwner(ownerEmail);
        MessClosure closure = closureRepository.findById(closureId)
                .orElseThrow(() -> new IllegalArgumentException("Mess closure not found."));

        if (closure.getClosureStatus() != MessClosure.ClosureStatus.ACTIVE) {
            throw new IllegalArgumentException("This mess closure has already been cancelled.");
        }

        List<MessClosureDeduction> rows =
                deductionRepository.findAllByMessClosure_MessClosureId(closureId);

        for (MessClosureDeduction row : rows) {
            if (row.getDeductionStatus() == MessClosureDeduction.DeductionStatus.APPLIED
                    && (row.getBillVersion() == null
                    || row.getBillVersion().getVersionStatus() != BillVersion.VersionStatus.DRAFT)) {
                throw new IllegalStateException(
                        "This closure cannot be cancelled because at least one deduction is no longer in a DRAFT bill version. Confirmed bills are never changed.");
            }
        }

        for (MessClosureDeduction row : rows) {
            if (row.getDeductionStatus() == MessClosureDeduction.DeductionStatus.APPLIED) {
                BillItem item = billItemRepository
                        .findBySourceTypeAndSourceId(SOURCE_TYPE, row.getClosureDeductionId())
                        .orElseThrow(() -> new IllegalStateException(
                                "The draft bill deduction item could not be found. Cancellation was stopped."));
                BillVersion version = row.getBillVersion();
                BigDecimal newDeductions = version.getTotalDeductions()
                        .subtract(row.getDeductionAmount()).max(BigDecimal.ZERO);
                version.setTotalDeductions(newDeductions);
                version.setGrandTotal(
                        version.getTotalBeforeDeductions().subtract(newDeductions));
                version.setChangeReason(
                        "Mess closure deduction cancelled for closure #" + closureId);
                billItemRepository.delete(item);
                billVersionRepository.save(version);
            }

            row.setDeductionStatus(MessClosureDeduction.DeductionStatus.CANCELLED);
            deductionRepository.save(row);

            String message = "The mess closure for " + row.getClosureDate()
                    + " has been cancelled. Its closure deduction has been reversed where it was applied. Reason: "
                    + closure.getReason();
            sendNotificationAndEmail(row, "Mess closure cancelled", message);
        }

        closure.setClosureStatus(MessClosure.ClosureStatus.CANCELLED);
        closure.setCancelledBy(owner);
        closure.setCancelledAt(LocalDateTime.now(INDIA_ZONE));
        closureRepository.save(closure);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("closureId", closureId);
        response.put("status", "CANCELLED");
        response.put("affectedCustomerDays", rows.size());
        response.put("message", "Closure cancelled. Draft deductions were reversed; confirmed bills were not changed.");
        return response;
    }

    private void processOne(MessClosureDeduction row) {
        if (row.getDeductionStatus() != MessClosureDeduction.DeductionStatus.PENDING) {
            return;
        }

        MonthlyBill bill = monthlyBillRepository
                .findAllByCustomer_UserIdOrderByBillingStartDateDesc(row.getCustomer().getUserId())
                .stream()
                .filter(candidate -> candidate.getBillType() == MonthlyBill.BillType.MONTHLY)
                .filter(candidate -> candidate.getBillStatus() != MonthlyBill.BillStatus.VOID)
                .filter(candidate -> !row.getClosureDate().isBefore(candidate.getBillingStartDate())
                        && !row.getClosureDate().isAfter(candidate.getBillingEndDate()))
                .findFirst()
                .orElse(null);

        if (bill == null) {
            sendInitialPendingNotification(row,
                    "The mess was closed on " + row.getClosureDate()
                    + " (" + row.getMessClosure().getReason()
                    + "). Your full-day closure deduction is pending because a monthly bill covering this date is not available yet. It will be added when a suitable DRAFT bill is available.");
            return;
        }

        row.setMonthlyBill(bill);

        List<BillVersion> drafts =
                billVersionRepository.findAllByMonthlyBill_BillIdOrderByVersionNumberDesc(
                        bill.getBillId()).stream()
                        .filter(v -> v.getVersionStatus() == BillVersion.VersionStatus.DRAFT)
                        .toList();

        if (drafts.isEmpty()) {
            deductionRepository.save(row);
            sendInitialPendingNotification(row,
                    "The mess was closed on " + row.getClosureDate()
                    + " (" + row.getMessClosure().getReason()
                    + "). Your full-day closure deduction is pending. The existing confirmed bill has not been changed; the deduction will be applied only when a DRAFT bill version is available.");
            return;
        }
        if (drafts.size() > 1) {
            throw new IllegalStateException(
                    "Multiple DRAFT versions exist for Bill #" + bill.getBillId()
                    + ". Resolve them before processing mess-closure deductions.");
        }

        BillVersion version = drafts.get(0);
        BigDecimal existingSharedDeductions =
                billItemRepository.calculateTotalSharedAbsenceAndClosureDeductions(
                        version.getVersionId(),
                        BillItem.ItemType.ABSENCE_DEDUCTION,
                        BillItem.ItemType.MESS_CLOSURE_DEDUCTION);
        if (existingSharedDeductions == null) existingSharedDeductions = BigDecimal.ZERO;

        BigDecimal remainingLimit =
                bill.getMonthlyFee().subtract(existingSharedDeductions)
                        .max(BigDecimal.ZERO);

        if (remainingLimit.signum() <= 0) {
            row.setDeductionStatus(MessClosureDeduction.DeductionStatus.NOT_ELIGIBLE);
            row.setMonthlyBill(bill);
            row.setBillVersion(version);
            row.setDeductionAmount(BigDecimal.ZERO);
            deductionRepository.save(row);
            sendInitialPendingNotification(row,
                    "The mess was closed on " + row.getClosureDate()
                    + ", but no additional deduction could be applied because the combined absence and closure deductions have already reached the monthly mess-fee limit.");
            return;
        }

        long billingDays = ChronoUnit.DAYS.between(
                bill.getBillingStartDate(), bill.getBillingEndDate()) + 1;
        if (billingDays <= 0) {
            throw new IllegalStateException("Bill #" + bill.getBillId()
                    + " has an invalid billing period.");
        }

        BigDecimal dailyRate = bill.getMonthlyFee().divide(
                BigDecimal.valueOf(billingDays), 2, RoundingMode.HALF_UP);
        BigDecimal actualDeduction = dailyRate.min(remainingLimit)
                .setScale(2, RoundingMode.HALF_UP);

        if (actualDeduction.signum() <= 0) {
            row.setDeductionStatus(MessClosureDeduction.DeductionStatus.NOT_ELIGIBLE);
            row.setMonthlyBill(bill);
            row.setBillVersion(version);
            row.setDeductionAmount(BigDecimal.ZERO);
            deductionRepository.save(row);
            sendInitialPendingNotification(row,
                    "The mess was closed on " + row.getClosureDate()
                    + ", but the calculated deduction is zero.");
            return;
        }

        BillItem item = new BillItem();
        item.setBillVersion(version);
        item.setItemType(BillItem.ItemType.MESS_CLOSURE_DEDUCTION);
        item.setDescription("Full-day mess closure deduction for " + row.getClosureDate());
        item.setQuantity(BigDecimal.ONE);
        item.setUnitPrice(actualDeduction.negate());
        item.setTotalAmount(actualDeduction.negate());
        item.setServiceDate(row.getClosureDate());
        item.setSourceType(SOURCE_TYPE);
        item.setSourceId(row.getClosureDeductionId());
        billItemRepository.saveAndFlush(item);

        version.setTotalDeductions(version.getTotalDeductions().add(actualDeduction));
        version.setGrandTotal(version.getTotalBeforeDeductions()
                .subtract(version.getTotalDeductions()));
        version.setChangeReason("Full-day mess closure deduction added for "
                + row.getClosureDate());
        billVersionRepository.save(version);

        row.setMonthlyBill(bill);
        row.setBillVersion(version);
        row.setDeductionAmount(actualDeduction);
        row.setDeductionStatus(MessClosureDeduction.DeductionStatus.APPLIED);
        row.setAppliedAt(LocalDateTime.now(INDIA_ZONE));
        deductionRepository.save(row);

        String message = "The mess was closed for the full day on " + row.getClosureDate()
                + ". A deduction of Rs. " + actualDeduction
                + " has been added to DRAFT Bill #" + bill.getBillId()
                + ". Reason: " + row.getMessClosure().getReason()
                + ". The amount will be reflected when the bill is confirmed.";
        if (Boolean.TRUE.equals(row.getInitialNotificationSent())) {
            if (!Boolean.TRUE.equals(row.getAppliedNotificationSent())) {
                sendNotificationAndEmail(row, "Mess closure deduction applied", message);
                row.setAppliedNotificationSent(true);
                deductionRepository.save(row);
            }
        } else {
            sendNotificationAndEmail(row, "Mess closure deduction", message);
            row.setInitialNotificationSent(true);
            row.setAppliedNotificationSent(true);
            deductionRepository.save(row);
        }
    }

    private void sendInitialPendingNotification(MessClosureDeduction row, String message) {
        if (!Boolean.TRUE.equals(row.getInitialNotificationSent())) {
            sendNotificationAndEmail(row, "Mess closure recorded", message);
            row.setInitialNotificationSent(true);
            deductionRepository.save(row);
        }
    }

    private void sendNotificationAndEmail(
            MessClosureDeduction row, String title, String message) {
        User customer = row.getCustomer();
        notificationService.createNotification(
                customer.getUserId(),
                title,
                message,
                Notification.NotificationType.BILL,
                "MESS_CLOSURE",
                row.getMessClosure().getMessClosureId());

        brevoEmailService.sendTextEmail(
                customer.getEmail(),
                customer.getFullName(),
                title,
                message);
    }

    private User validateOwner(String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new IllegalArgumentException("Owner account not found."));
        if (owner.getRole() != User.Role.OWNER
                || owner.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException("Only an active Owner can manage mess closures.");
        }
        return owner;
    }

    private Map<String, Object> closureSummary(
            MessClosure closure, List<MessClosureDeduction> rows,
            int applied, int pending, int notEligible) {
        BigDecimal total = rows.stream()
                .filter(r -> r.getDeductionStatus() == MessClosureDeduction.DeductionStatus.APPLIED)
                .map(MessClosureDeduction::getDeductionAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("closureId", closure.getMessClosureId());
        response.put("startDate", closure.getStartDate());
        response.put("endDate", closure.getEndDate());
        response.put("reason", closure.getReason());
        response.put("status", closure.getClosureStatus().name());
        response.put("eligibleCustomerDays", rows.size());
        response.put("appliedCustomerDays", applied);
        response.put("pendingCustomerDays", pending);
        response.put("notEligibleCustomerDays", notEligible);
        response.put("totalDeductionApplied", total);
        response.put("message", "Closure saved. Only DRAFT bill versions were changed; pending rows can be processed again later.");
        return response;
    }
}
