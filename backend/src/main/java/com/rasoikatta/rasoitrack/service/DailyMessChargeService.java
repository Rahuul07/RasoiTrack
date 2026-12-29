package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.GenerateDailyChargesRequest;
import com.rasoikatta.rasoitrack.entity.*;
import com.rasoikatta.rasoitrack.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class DailyMessChargeService {

    private final UserRepository userRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final DailyMessChargeRepository dailyMessChargeRepository;
    private final MessFeeHistoryRepository messFeeHistoryRepository;
    private final CustomerMembershipRepository customerMembershipRepository;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final BillVersionRepository billVersionRepository;
    private final BillItemRepository billItemRepository;

    public DailyMessChargeService(
            UserRepository userRepository,
            MonthlyBillRepository monthlyBillRepository,
            DailyMessChargeRepository dailyMessChargeRepository,
            MessFeeHistoryRepository messFeeHistoryRepository,
            CustomerMembershipRepository customerMembershipRepository,
            PaymentAllocationRepository paymentAllocationRepository,
            BillVersionRepository billVersionRepository,
            BillItemRepository billItemRepository) {

        this.userRepository = userRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.dailyMessChargeRepository = dailyMessChargeRepository;
        this.messFeeHistoryRepository = messFeeHistoryRepository;
        this.customerMembershipRepository = customerMembershipRepository;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.billVersionRepository = billVersionRepository;
        this.billItemRepository = billItemRepository;
    }

    @Transactional
    public Map<String, Object> generateDailyCharges(
            Long billId,
            String ownerEmail,
            GenerateDailyChargesRequest request) {

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Owner account not found."));

        if (owner.getRole() != User.Role.OWNER
                || owner.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Only an active Owner can generate daily charges.");
        }

        MonthlyBill bill = monthlyBillRepository.findById(billId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Bill not found."));

        if (bill.getBillStatus() != MonthlyBill.BillStatus.CONFIRMED) {
            throw new IllegalArgumentException(
                    "Daily charges can only be generated for confirmed bills.");
        }

        if (bill.getDueDate() == null
                || bill.getBillingStartDate() == null
                || bill.getBillingEndDate() == null) {
            throw new IllegalArgumentException(
                    "Bill dates are incomplete.");
        }

        LocalDate asOfDate = request.getAsOfDate() == null
                ? LocalDate.now()
                : request.getAsOfDate();

        if (asOfDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Calculation date cannot be in the future.");
        }

        long periodDays = ChronoUnit.DAYS.between(
                bill.getBillingStartDate(),
                bill.getBillingEndDate()) + 1;

        if (periodDays <= 0) {
            throw new IllegalArgumentException(
                    "Invalid billing period.");
        }

        BillVersion confirmedVersion = billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        billId, BillVersion.VersionStatus.CONFIRMED)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Confirmed bill version not found."));

        BigDecimal grandTotal = confirmedVersion.getGrandTotal();

        if (grandTotal == null || grandTotal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Invalid bill total.");
        }

        LocalDate fullPaymentDate = findFullPaymentDate(
                billId, grandTotal);

        List<CustomerMembership> memberships =
                customerMembershipRepository.findMembershipsOverlappingBillingPeriod(
                        bill.getCustomer().getUserId(),
                        bill.getBillingStartDate(),
                        bill.getBillingEndDate());

        if (memberships.isEmpty()) {
            throw new IllegalArgumentException(
                    "No membership history found for this billing period.");
        }

        CustomerMembership membership = memberships.get(0);
        LocalDate leavingDate = membership.getLeavingDate();

        LocalDate startDate = bill.getDueDate().plusDays(1);
        LocalDate endDate = asOfDate;

        if (fullPaymentDate != null
                && !fullPaymentDate.isAfter(endDate)) {
            endDate = fullPaymentDate.minusDays(1);
        }

        if (leavingDate != null && !leavingDate.isAfter(endDate)) {
            endDate = leavingDate.minusDays(1);
        }

        int generatedCount = 0;
        BigDecimal generatedAmount = BigDecimal.ZERO;

        for (LocalDate date = startDate;
             !date.isAfter(endDate);
             date = date.plusDays(1)) {

            if (dailyMessChargeRepository
                    .existsByBill_BillIdAndChargeDate(billId, date)) {
                continue;
            }

            List<MessFeeHistory> applicableFees =
                    messFeeHistoryRepository.findApplicableFees(date);

            if (applicableFees.isEmpty()) {
                throw new IllegalArgumentException(
                        "No applicable monthly fee found for " + date);
            }

            MessFeeHistory fee = applicableFees.get(0);

            BigDecimal dailyAmount = fee.getMonthlyFee().divide(
                    BigDecimal.valueOf(periodDays),
                    2,
                    RoundingMode.HALF_UP);

            DailyMessCharge charge = new DailyMessCharge();

            charge.setBill(bill);
            charge.setCustomerId(bill.getCustomer().getUserId());
            charge.setChargeDate(date);
            charge.setApplicableMonthlyFee(fee.getMonthlyFee());
            charge.setRatePeriodStart(fee.getEffectiveFrom());
            charge.setRatePeriodEnd(fee.getEffectiveUntil());
            charge.setPeriodDayCount((int) periodDays);
            charge.setDailyAmount(dailyAmount);

            dailyMessChargeRepository.save(charge);

            generatedCount++;
            generatedAmount = generatedAmount.add(dailyAmount);
        }

        // Attach all recorded daily charges to the bill's draft version.
        BillVersion draftVersion = attachChargesToDraftVersion(
                bill, owner, confirmedVersion);

        BigDecimal totalDailyCharges =
                dailyMessChargeRepository.calculateTotalDailyCharges(billId);

        if (totalDailyCharges == null) {
            totalDailyCharges = BigDecimal.ZERO;
        }

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("message", "Daily charge calculation completed.");
        response.put("billId", billId);
        response.put("calculatedThrough", asOfDate);
        response.put("generatedChargeCount", generatedCount);
        response.put("newChargesAmount", generatedAmount);
        response.put("totalDailyCharges", totalDailyCharges);
        response.put("draftVersionNumber", draftVersion.getVersionNumber());
        response.put("draftGrandTotal", draftVersion.getGrandTotal());
        response.put("versionStatus", draftVersion.getVersionStatus().name());
        response.put("fullPaymentDate", fullPaymentDate);
        response.put("discontinuationDate", leavingDate);

        return response;
    }

    private BillVersion attachChargesToDraftVersion(
            MonthlyBill bill,
            User owner,
            BillVersion confirmedVersion) {

        Long billId = bill.getBillId();

        List<DailyMessCharge> charges =
                dailyMessChargeRepository
                        .findAllByBill_BillIdOrderByChargeDateAsc(billId);

        if (charges.isEmpty()) {
            return confirmedVersion;
        }

        BillVersion draftVersion = billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatus(
                        billId, BillVersion.VersionStatus.DRAFT)
                .orElse(null);

        if (draftVersion == null) {

            BillVersion latestVersion = billVersionRepository
                    .findFirstByMonthlyBill_BillIdOrderByVersionNumberDesc(
                            billId)
                    .orElse(confirmedVersion);

            draftVersion = new BillVersion();
            draftVersion.setMonthlyBill(bill);
            draftVersion.setVersionNumber(
                    latestVersion.getVersionNumber() + 1);
            draftVersion.setVersionStatus(
                    BillVersion.VersionStatus.DRAFT);
            draftVersion.setCreatedBy(owner);
            draftVersion.setChangeReason(
                    "Daily mess charges added.");

            draftVersion.setTotalBeforeDeductions(
                    confirmedVersion.getTotalBeforeDeductions());
            draftVersion.setTotalDeductions(
                    confirmedVersion.getTotalDeductions());
            draftVersion.setGrandTotal(
                    confirmedVersion.getGrandTotal());

            draftVersion = billVersionRepository.save(draftVersion);

            // Copy all existing items from the confirmed version.
            List<BillItem> existingItems =
                    billItemRepository
                            .findAllByBillVersion_VersionIdOrderByBillItemIdAsc(
                                    confirmedVersion.getVersionId());

            for (BillItem oldItem : existingItems) {

                BillItem newItem = new BillItem();

                newItem.setBillVersion(draftVersion);
                newItem.setItemType(oldItem.getItemType());
                newItem.setDescription(oldItem.getDescription());
                newItem.setQuantity(oldItem.getQuantity());
                newItem.setUnitPrice(oldItem.getUnitPrice());
                newItem.setTotalAmount(oldItem.getTotalAmount());
                newItem.setServiceDate(oldItem.getServiceDate());
                newItem.setSourceType(oldItem.getSourceType());
                newItem.setSourceId(oldItem.getSourceId());

                billItemRepository.save(newItem);
            }
        }

        List<BillItem> existingDraftItems =
                billItemRepository
                        .findAllByBillVersion_VersionIdAndItemType(
                                draftVersion.getVersionId(),
                                BillItem.ItemType.DAILY_MESS_CHARGE);

        Set<Long> attachedChargeIds = new HashSet<>();

        for (BillItem item : existingDraftItems) {
            if ("DAILY_MESS_CHARGE".equals(item.getSourceType())
                    && item.getSourceId() != null) {
                attachedChargeIds.add(item.getSourceId());
            }
        }

        BigDecimal newlyAddedAmount = BigDecimal.ZERO;

        for (DailyMessCharge charge : charges) {

            if (attachedChargeIds.contains(charge.getChargeId())) {
                continue;
            }

            BillItem item = new BillItem();

            item.setBillVersion(draftVersion);
            item.setItemType(BillItem.ItemType.DAILY_MESS_CHARGE);
            item.setDescription(
                    "Daily mess charge for " + charge.getChargeDate());
            item.setQuantity(BigDecimal.ONE);
            item.setUnitPrice(charge.getDailyAmount());
            item.setTotalAmount(charge.getDailyAmount());
            item.setServiceDate(charge.getChargeDate());
            item.setSourceType("DAILY_MESS_CHARGE");
            item.setSourceId(charge.getChargeId());

            billItemRepository.save(item);

            newlyAddedAmount = newlyAddedAmount.add(
                    charge.getDailyAmount());
        }

        if (newlyAddedAmount.compareTo(BigDecimal.ZERO) > 0) {

            BigDecimal totalBeforeDeductions =
                    draftVersion.getTotalBeforeDeductions()
                            .add(newlyAddedAmount);

            BigDecimal totalDeductions =
                    draftVersion.getTotalDeductions();

            draftVersion.setTotalBeforeDeductions(
                    totalBeforeDeductions);

            draftVersion.setGrandTotal(
                    totalBeforeDeductions.subtract(totalDeductions));

            draftVersion.setChangeReason(
                    "Daily mess charges added through "
                            + LocalDate.now());
        }

        return billVersionRepository.save(draftVersion);
    }

    private LocalDate findFullPaymentDate(
            Long billId,
            BigDecimal grandTotal) {

        List<PaymentAllocation> allocations =
                new ArrayList<>(
                        paymentAllocationRepository
                                .findAllByBill_BillIdOrderByCreatedAtAsc(billId));

        allocations.sort(Comparator.comparing(
                allocation -> allocation.getPayment().getPaymentDate()));

        BigDecimal totalAllocated = BigDecimal.ZERO;

        for (PaymentAllocation allocation : allocations) {

            totalAllocated = totalAllocated.add(
                    allocation.getAllocatedAmount());

            if (totalAllocated.compareTo(grandTotal) >= 0) {
                return allocation.getPayment()
                        .getPaymentDate()
                        .toLocalDate();
            }
        }

        return null;
    }
}