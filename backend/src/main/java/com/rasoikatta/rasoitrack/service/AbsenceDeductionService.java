package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.AbsenceDeductionEvaluationResponse;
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
import java.util.List;
import java.util.Optional;

@Service
public class AbsenceDeductionService {

    private static final String SOURCE_TYPE = "ABSENCE_REQUEST";
    private static final ZoneId INDIA_ZONE = ZoneId.of("Asia/Kolkata");

    private final CustomerAbsenceRequestRepository absenceRepository;
    private final MealAttendanceRepository attendanceRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final BillItemRepository billItemRepository;
    private final UserRepository userRepository;
    private final CustomerMembershipRepository membershipRepository;

    public AbsenceDeductionService(
            CustomerAbsenceRequestRepository absenceRepository,
            MealAttendanceRepository attendanceRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            BillItemRepository billItemRepository,
            UserRepository userRepository,
            CustomerMembershipRepository membershipRepository
    ) {
        this.absenceRepository = absenceRepository;
        this.attendanceRepository = attendanceRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.billItemRepository = billItemRepository;
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
    }

    @Transactional
    public AbsenceDeductionEvaluationResponse evaluateRequest(
            Long requestId,
            String ownerEmail
    ) {

        validateOwner(ownerEmail);

        CustomerAbsenceRequest request = absenceRepository.findById(requestId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Absence request not found.")
                );

        if (request.getRequestStatus()
                != CustomerAbsenceRequest.RequestStatus.APPROVED) {
            throw new IllegalArgumentException(
                    "Only approved absence requests can be evaluated."
            );
        }

        if (request.getDeductionStatus()
                != CustomerAbsenceRequest.DeductionStatus.PENDING) {
            throw new IllegalArgumentException(
                    "This absence request has already been evaluated."
            );
        }

        LocalDate today = LocalDate.now(INDIA_ZONE);

        if (!request.getEndDate().isBefore(today)) {
            throw new IllegalArgumentException(
                    "The complete absence period must pass before evaluation."
            );
        }

        Long customerId = request.getCustomer().getUserId();

        // Verify that one membership covers the complete absence period.
        boolean membershipCoversPeriod = membershipRepository
                .findAllByCustomer_UserIdOrderByJoiningDateDesc(customerId)
                .stream()
                .anyMatch(membership ->
                        !membership.getJoiningDate().isAfter(request.getStartDate())
                                && (membership.getLeavingDate() == null
                                || !membership.getLeavingDate().isBefore(request.getEndDate()))
                );

        if (!membershipCoversPeriod) {
            markNotEligible(
                    request,
                    "The requested absence period is outside the customer's mess membership dates."
            );

            return response(
                    request,
                    "NOT_ELIGIBLE",
                    BigDecimal.ZERO,
                    null,
                    null,
                    request.getDeductionReason()
            );
        }

        // Check whether another overlapping request is awaiting review.
        List<CustomerAbsenceRequest> pendingOverlaps =
                absenceRepository
                        .findAllByCustomer_UserIdAndRequestStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                                customerId,
                                CustomerAbsenceRequest.RequestStatus.PENDING,
                                request.getEndDate(),
                                request.getStartDate()
                        );

        if (!pendingOverlaps.isEmpty()) {
            return response(
                    request,
                    "PENDING",
                    BigDecimal.ZERO,
                    null,
                    null,
                    "Another overlapping absence request is awaiting Owner review. Evaluate again after it is reviewed."
            );
        }

        // Check for other approved overlapping requests.
        List<CustomerAbsenceRequest> approvedOverlaps =
                absenceRepository
                        .findAllByCustomer_UserIdAndRequestStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                                customerId,
                                CustomerAbsenceRequest.RequestStatus.APPROVED,
                                request.getEndDate(),
                                request.getStartDate()
                        );

        List<CustomerAbsenceRequest> actualOverlaps =
                approvedOverlaps.stream()
                        .filter(other ->
                                !other.getRequestId().equals(requestId)
                        )
                        .toList();

        if (!actualOverlaps.isEmpty()) {

            for (CustomerAbsenceRequest overlapping : actualOverlaps) {
                markNotEligible(
                        overlapping,
                        "Overlapping approved absence requests are not eligible for deductions."
                );
            }

            markNotEligible(
                    request,
                    "This request overlaps another approved absence request. Neither request receives a deduction."
            );

            return response(
                    request,
                    "NOT_ELIGIBLE",
                    BigDecimal.ZERO,
                    null,
                    null,
                    request.getDeductionReason()
            );
        }

        // Check all nine meal attendance records.
        List<MealAttendance> attendanceRecords =
                attendanceRepository
                        .findAllByCustomer_UserIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                                customerId,
                                request.getStartDate(),
                                request.getEndDate()
                        );

        for (LocalDate date = request.getStartDate();
             !date.isAfter(request.getEndDate());
             date = date.plusDays(1)) {

            final LocalDate currentDate = date;

            for (MealAttendance.MealType mealType :
                    MealAttendance.MealType.values()) {

                Optional<MealAttendance> record =
                        attendanceRecords.stream()
                                .filter(attendance ->
                                        attendance.getAttendanceDate().equals(currentDate)
                                                && attendance.getMealType() == mealType
                                )
                                .findFirst();

                if (record.isEmpty()) {
                    markNotEligible(
                            request,
                            "Attendance is missing for " + mealType
                                    + " on " + date + "."
                    );

                    return response(
                            request,
                            "NOT_ELIGIBLE",
                            BigDecimal.ZERO,
                            null,
                            null,
                            request.getDeductionReason()
                    );
                }

                if (record.get().getAttendanceStatus()
                        != MealAttendance.AttendanceStatus.MISSED) {

                    markNotEligible(
                            request,
                            "A meal was marked PRESENT during the requested absence period."
                    );

                    return response(
                            request,
                            "NOT_ELIGIBLE",
                            BigDecimal.ZERO,
                            null,
                            null,
                            request.getDeductionReason()
                    );
                }
            }
        }

        // Find the monthly bill covering the complete absence period.
        MonthlyBill bill = monthlyBillRepository
                .findFirstByCustomer_UserIdAndBillTypeAndBillingStartDateLessThanEqualAndBillingEndDateGreaterThanEqualAndBillStatusNot(
                        customerId,
                        MonthlyBill.BillType.MONTHLY,
                        request.getStartDate(),
                        request.getEndDate(),
                        MonthlyBill.BillStatus.VOID
                )
                .orElse(null);

        if (bill == null) {
            return response(
                    request,
                    "PENDING",
                    BigDecimal.ZERO,
                    null,
                    null,
                    "No monthly bill covering the complete absence period was found. Evaluate again after the bill is generated."
            );
        }

        // Only a DRAFT version can receive a new deduction.
        List<BillVersion> versions =
                billVersionRepository
                        .findAllByMonthlyBill_BillIdOrderByVersionNumberDesc(
                                bill.getBillId()
                        );

        List<BillVersion> draftVersions =
                versions.stream()
                        .filter(version ->
                                version.getVersionStatus()
                                        == BillVersion.VersionStatus.DRAFT
                        )
                        .toList();

        if (draftVersions.isEmpty()) {
            return response(
                    request,
                    "PENDING",
                    BigDecimal.ZERO,
                    bill.getBillId(),
                    null,
                    "No DRAFT bill version is available. The confirmed bill has not been changed."
            );
        }

        if (draftVersions.size() > 1) {
            throw new IllegalStateException(
                    "Multiple DRAFT versions exist for this bill. Resolve them before evaluating deductions."
            );
        }

        BillVersion version = draftVersions.get(0);

        // Prevent duplicate deduction records.
        if (billItemRepository.existsBySourceTypeAndSourceId(
                SOURCE_TYPE,
                requestId
        )) {
            throw new IllegalStateException(
                    "A bill item already exists for this absence request."
            );
        }

        // Calculate deduction using the actual billing period.
        long billingDays = ChronoUnit.DAYS.between(
                bill.getBillingStartDate(),
                bill.getBillingEndDate()
        ) + 1;

        if (billingDays <= 0) {
            throw new IllegalStateException(
                    "The monthly bill has an invalid billing period."
            );
        }

        BigDecimal calculatedDeduction =
                bill.getMonthlyFee()
                        .multiply(BigDecimal.valueOf(3))
                        .divide(
                                BigDecimal.valueOf(billingDays),
                                2,
                                RoundingMode.HALF_UP
                        );

        // Enforce the maximum absence deduction of the monthly fee.
        BigDecimal existingAbsenceDeductions =
                billItemRepository.calculateTotalSharedAbsenceAndClosureDeductions(
                        version.getVersionId(),
                        BillItem.ItemType.ABSENCE_DEDUCTION,
                        BillItem.ItemType.MESS_CLOSURE_DEDUCTION
                );

        if (existingAbsenceDeductions == null) {
            existingAbsenceDeductions = BigDecimal.ZERO;
        }

        BigDecimal remainingLimit =
                bill.getMonthlyFee().subtract(existingAbsenceDeductions);

        if (remainingLimit.compareTo(BigDecimal.ZERO) <= 0) {
            markNotEligible(
                    request,
                    "The combined absence and mess-closure deduction limit for this monthly bill has already been reached."
            );

            return response(
                    request,
                    "NOT_ELIGIBLE",
                    BigDecimal.ZERO,
                    bill.getBillId(),
                    version.getVersionId(),
                    request.getDeductionReason()
            );
        }

        BigDecimal actualDeduction =
                calculatedDeduction.min(remainingLimit)
                        .setScale(2, RoundingMode.HALF_UP);

        if (actualDeduction.compareTo(BigDecimal.ZERO) <= 0) {
            markNotEligible(
                    request,
                    "The calculated absence deduction is zero."
            );

            return response(
                    request,
                    "NOT_ELIGIBLE",
                    BigDecimal.ZERO,
                    bill.getBillId(),
                    version.getVersionId(),
                    request.getDeductionReason()
            );
        }

        // Create the negative bill item.
        BillItem item = new BillItem();

        item.setBillVersion(version);
        item.setItemType(BillItem.ItemType.ABSENCE_DEDUCTION);
        item.setDescription(
                "Approved three-day absence deduction: "
                        + request.getStartDate()
                        + " to "
                        + request.getEndDate()
        );
        item.setQuantity(BigDecimal.ONE);
        item.setUnitPrice(actualDeduction.negate());
        item.setTotalAmount(actualDeduction.negate());
        item.setServiceDate(request.getStartDate());
        item.setSourceType(SOURCE_TYPE);
        item.setSourceId(requestId);

        billItemRepository.save(item);

        // Update the bill version totals.
        BigDecimal newTotalDeductions =
                version.getTotalDeductions().add(actualDeduction);

        BigDecimal newGrandTotal =
                version.getTotalBeforeDeductions()
                        .subtract(newTotalDeductions);

        version.setTotalDeductions(newTotalDeductions);
        version.setGrandTotal(newGrandTotal);

        billVersionRepository.save(version);

        // Update the absence request.
        request.setDeductionStatus(
                CustomerAbsenceRequest.DeductionStatus.ELIGIBLE
        );
        request.setDeductionAmount(actualDeduction);
        request.setDeductionBillId(bill.getBillId());
        request.setEvaluatedAt(LocalDateTime.now(INDIA_ZONE));
        request.setDeductionReason(
                "All nine meals were marked MISSED. The approved absence deduction was added to the draft bill."
        );

        absenceRepository.save(request);

        return response(
                request,
                "ELIGIBLE",
                actualDeduction,
                bill.getBillId(),
                version.getVersionId(),
                "Absence deduction successfully added to the DRAFT bill version."
        );
    }

    private void validateOwner(String ownerEmail) {

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Owner account not found.")
                );

        if (owner.getRole() != User.Role.OWNER
                || owner.getAccountStatus() != User.AccountStatus.ACTIVE) {

            throw new IllegalArgumentException(
                    "Only an active Owner can evaluate absence deductions."
            );
        }
    }

    private void markNotEligible(
            CustomerAbsenceRequest request,
            String reason
    ) {
        request.setDeductionStatus(
                CustomerAbsenceRequest.DeductionStatus.NOT_ELIGIBLE
        );
        request.setDeductionAmount(BigDecimal.ZERO);
        request.setDeductionBillId(null);
        request.setEvaluatedAt(LocalDateTime.now(INDIA_ZONE));
        request.setDeductionReason(reason);

        absenceRepository.save(request);
    }

    private AbsenceDeductionEvaluationResponse response(
            CustomerAbsenceRequest request,
            String status,
            BigDecimal amount,
            Long billId,
            Long versionId,
            String message
    ) {
        return new AbsenceDeductionEvaluationResponse(
                request.getRequestId(),
                status,
                amount,
                billId,
                versionId,
                message
        );
    }
}