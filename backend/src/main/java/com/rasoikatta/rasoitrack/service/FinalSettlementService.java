
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.FinalSettlementResponse;
import com.rasoikatta.rasoitrack.dto.GenerateFinalSettlementRequest;
import com.rasoikatta.rasoitrack.entity.*;
import com.rasoikatta.rasoitrack.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class FinalSettlementService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final String DAILY_CHARGE_SOURCE = "DAILY_MESS_CHARGE";

    private final UserRepository userRepository;
    private final CustomerMembershipRepository membershipRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final BillItemRepository billItemRepository;
    private final MealAttendanceRepository attendanceRepository;
    private final MealPriceRepository mealPriceRepository;
    private final ExtraOrderRepository extraOrderRepository;
    private final DailyMessChargeRepository dailyChargeRepository;
    private final PaymentAllocationRepository allocationRepository;
    private final BillBalanceTransferRepository balanceTransferRepository;

    public FinalSettlementService(
            UserRepository userRepository,
            CustomerMembershipRepository membershipRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            BillItemRepository billItemRepository,
            MealAttendanceRepository attendanceRepository,
            MealPriceRepository mealPriceRepository,
            ExtraOrderRepository extraOrderRepository,
            DailyMessChargeRepository dailyChargeRepository,
            PaymentAllocationRepository allocationRepository,
            BillBalanceTransferRepository balanceTransferRepository) {

        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.billItemRepository = billItemRepository;
        this.attendanceRepository = attendanceRepository;
        this.mealPriceRepository = mealPriceRepository;
        this.extraOrderRepository = extraOrderRepository;
        this.dailyChargeRepository = dailyChargeRepository;
        this.allocationRepository = allocationRepository;
        this.balanceTransferRepository = balanceTransferRepository;
    }

    @Transactional
    public FinalSettlementResponse generateFinalSettlement(
            Long customerId,
            GenerateFinalSettlementRequest request,
            String ownerEmail) {

        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Owner account not found."));

        if (owner.getRole() != User.Role.OWNER
                || owner.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "Only an active Owner can generate final settlements.");
        }

        if (customerId == null || request == null
                || request.getMembershipId() == null) {
            throw new IllegalArgumentException(
                    "Customer ID and membership ID are required.");
        }

        User customer = userRepository.findById(customerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer not found."));

        if (customer.getRole() != User.Role.CUSTOMER) {
            throw new IllegalArgumentException(
                    "Final settlement can only be generated for a customer.");
        }

        CustomerMembership membership = membershipRepository
                .findById(request.getMembershipId())
                .orElseThrow(() ->
                        new IllegalArgumentException("Membership not found."));

        if (!membership.getCustomer().getUserId().equals(customerId)) {
            throw new IllegalArgumentException(
                    "This membership does not belong to the selected customer.");
        }

        if (membership.getMembershipStatus()
                != CustomerMembership.MembershipStatus.ENDED
                || membership.getLeavingDate() == null) {
            throw new IllegalArgumentException(
                    "Record the customer's discontinuation before generating final settlement.");
        }

        LocalDate leavingDate = membership.getLeavingDate();
        LocalDate settlementStartDate = membership.getJoiningDate();

        List<MonthlyBill> customerBills =
                monthlyBillRepository
                        .findAllByCustomer_UserIdOrderByBillingStartDateDesc(
                                customerId);

        LocalDate latestConfirmedMonthlyEnd = null;

        for (MonthlyBill existingBill : customerBills) {

            if (existingBill.getBillStatus()
                    == MonthlyBill.BillStatus.VOID) {
                continue;
            }

            if (existingBill.getBillType()
                    != MonthlyBill.BillType.MONTHLY) {
                continue;
            }

            LocalDate billStart = existingBill.getBillingStartDate();
            LocalDate billEnd = existingBill.getBillingEndDate();

            if (existingBill.getBillStatus()
                    == MonthlyBill.BillStatus.DRAFT
                    && billStart != null
                    && !billStart.isAfter(leavingDate)) {

                throw new IllegalArgumentException(
                        "A monthly bill is still in draft for this customer. "
                        + "Confirm or void that bill before generating final settlement.");
            }

            if (existingBill.getBillStatus()
                    != MonthlyBill.BillStatus.CONFIRMED) {
                continue;
            }

            if (billStart != null && !billStart.isAfter(leavingDate)
                    && (billEnd == null || !billEnd.isBefore(leavingDate))) {

                throw new IllegalArgumentException(
                        "A confirmed monthly bill already covers the customer's leaving date. "
                        + "Review that bill before generating final settlement.");
            }

            if (billEnd != null && billEnd.isBefore(leavingDate)
                    && (latestConfirmedMonthlyEnd == null
                    || billEnd.isAfter(latestConfirmedMonthlyEnd))) {

                latestConfirmedMonthlyEnd = billEnd;
            }
        }

        if (latestConfirmedMonthlyEnd != null
                && !latestConfirmedMonthlyEnd.plusDays(1)
                .isBefore(settlementStartDate)) {

            settlementStartDate = latestConfirmedMonthlyEnd.plusDays(1);
        }

        if (settlementStartDate.isAfter(leavingDate)) {
            throw new IllegalArgumentException(
                    "There are no unbilled membership dates to settle.");
        }

        // Prevent overlapping monthly or final-settlement bills.
        for (MonthlyBill existingBill : customerBills) {

            if (existingBill.getBillStatus()
                    == MonthlyBill.BillStatus.VOID) {
                continue;
            }

            LocalDate existingStart = existingBill.getBillingStartDate();
            LocalDate existingEnd = existingBill.getBillingEndDate();

            if (existingStart == null || existingEnd == null) {
                continue;
            }

            boolean overlaps =
                    !existingStart.isAfter(leavingDate)
                    && !existingEnd.isBefore(settlementStartDate);

            if (overlaps) {
                throw new IllegalArgumentException(
                        "Another non-void bill already covers part of this settlement period. "
                        + "Review that bill before generating final settlement.");
            }
        }

        BigDecimal mealCharges = ZERO;
        BigDecimal extraCharges = ZERO;
        BigDecimal dailyCharges = ZERO;

        BigDecimal previousBalance = calculatePreviousBalance(
                customerBills, settlementStartDate);

        List<BillItem> items = new ArrayList<>();

        // Charge only meals marked PRESENT, using the historical price.
        List<MealAttendance> attendanceRecords =
                attendanceRepository
                        .findAllByCustomer_UserIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                                customerId, settlementStartDate, leavingDate);

        for (MealAttendance attendance : attendanceRecords) {

            if (attendance.getAttendanceStatus()
                    != MealAttendance.AttendanceStatus.PRESENT) {
                continue;
            }

            MealPrice.MealType mealType =
                    MealPrice.MealType.valueOf(
                            attendance.getMealType().name());

            List<MealPrice> applicablePrices =
                    mealPriceRepository.findApplicablePrices(
                            mealType, attendance.getAttendanceDate());

            if (applicablePrices.isEmpty()) {
                throw new IllegalArgumentException(
                        "No historical price found for "
                        + mealType + " on "
                        + attendance.getAttendanceDate() + ".");
            }

            BigDecimal price = applicablePrices.get(0).getPrice();

            if (price == null || price.signum() < 0) {
                throw new IllegalArgumentException(
                        "Invalid historical meal price for "
                        + mealType + " on "
                        + attendance.getAttendanceDate() + ".");
            }

            mealCharges = mealCharges.add(price);

            items.add(createItem(
                    null,
                    BillItem.ItemType.MEAL_CHARGE,
                    mealType + " - " + attendance.getAttendanceDate(),
                    BigDecimal.ONE,
                    price,
                    price,
                    attendance.getAttendanceDate(),
                    "MEAL_ATTENDANCE",
                    attendance.getAttendanceId()));
        }

        // Include extra orders recorded during the unsettled period.
        LocalDateTime startDateTime =
                settlementStartDate.atStartOfDay();

        LocalDateTime endDateTime =
                leavingDate.plusDays(1).atStartOfDay();

        List<ExtraOrder> extraOrders =
                extraOrderRepository
                        .findAllByCustomer_UserIdAndOrderDateGreaterThanEqualAndOrderDateLessThanOrderByOrderDateAsc(
                                customerId, startDateTime, endDateTime);

        for (ExtraOrder order : extraOrders) {

            if (order.getTotalAmount() == null
                    || order.getTotalAmount().signum() < 0
                    || order.getUnitPrice() == null
                    || order.getQuantity() == null
                    || order.getQuantity() <= 0) {

                throw new IllegalArgumentException(
                        "Invalid extra order amount or quantity for order "
                        + order.getOrderId() + ".");
            }

            extraCharges = extraCharges.add(order.getTotalAmount());

            items.add(createItem(
                    null,
                    BillItem.ItemType.EXTRA_ITEM,
                    order.getItemName(),
                    BigDecimal.valueOf(order.getQuantity()),
                    order.getUnitPrice(),
                    order.getTotalAmount(),
                    order.getOrderDate().toLocalDate(),
                    "EXTRA_ORDER",
                    order.getOrderId()));
        }

        // Include daily charges before the leaving date.
        // Do not include charges already attached to another bill version.
        List<DailyMessCharge> existingDailyCharges =
                dailyChargeRepository
                        .findAllByCustomerIdAndChargeDateBetweenOrderByChargeDateAsc(
                                customerId, settlementStartDate, leavingDate);

        for (DailyMessCharge charge : existingDailyCharges) {

            boolean alreadyIncluded =
                    billItemRepository.existsBySourceTypeAndSourceId(
                            DAILY_CHARGE_SOURCE,
                            charge.getChargeId());

            if (alreadyIncluded
                    || !charge.getChargeDate().isBefore(leavingDate)) {
                continue;
            }

            dailyCharges = dailyCharges.add(charge.getDailyAmount());

            items.add(createItem(
                    null,
                    BillItem.ItemType.DAILY_MESS_CHARGE,
                    "Daily mess charge - " + charge.getChargeDate(),
                    BigDecimal.ONE,
                    charge.getDailyAmount(),
                    charge.getDailyAmount(),
                    charge.getChargeDate(),
                    DAILY_CHARGE_SOURCE,
                    charge.getChargeId()));
        }

        if (previousBalance.compareTo(ZERO) > 0) {
            items.add(createItem(
                    null,
                    BillItem.ItemType.PREVIOUS_BALANCE,
                    "Previous unpaid bill balance",
                    BigDecimal.ONE,
                    previousBalance,
                    previousBalance,
                    null,
                    null,
                    null));
        }

        BigDecimal totalBeforeDeductions =
                mealCharges
                        .add(extraCharges)
                        .add(dailyCharges)
                        .add(previousBalance)
                        .setScale(2, RoundingMode.HALF_UP);

        // Final settlement does not apply absence deductions.
        BigDecimal totalDeductions = ZERO.setScale(2);
        BigDecimal grandTotal = totalBeforeDeductions;

        MonthlyBill finalBill = new MonthlyBill();
        finalBill.setCustomer(customer);
        finalBill.setBillType(MonthlyBill.BillType.FINAL_SETTLEMENT);
        finalBill.setBillingStartDate(settlementStartDate);
        finalBill.setBillingEndDate(leavingDate);
        finalBill.setMonthlyFee(ZERO);
        finalBill.setDueDate(leavingDate);
        finalBill.setPaymentStatus(MonthlyBill.PaymentStatus.PENDING);
        finalBill.setBillStatus(MonthlyBill.BillStatus.DRAFT);
        finalBill.setRemarks(request.getRemarks());

        finalBill = monthlyBillRepository.save(finalBill);

        BillVersion version = new BillVersion();
        version.setMonthlyBill(finalBill);
        version.setVersionNumber(1);
        version.setVersionStatus(BillVersion.VersionStatus.DRAFT);
        version.setTotalBeforeDeductions(totalBeforeDeductions);
        version.setTotalDeductions(totalDeductions);
        version.setGrandTotal(grandTotal);
        version.setCreatedBy(owner);
        version.setChangeReason("Initial final settlement");

        version = billVersionRepository.save(version);

        for (BillItem item : items) {
            item.setBillVersion(version);
            billItemRepository.save(item);
        }

        FinalSettlementResponse response =
                new FinalSettlementResponse();

        response.setBillId(finalBill.getBillId());
        response.setCustomerId(customerId);
        response.setMembershipId(membership.getMembershipId());
        response.setBillingStartDate(settlementStartDate);
        response.setLeavingDate(leavingDate);
        response.setMealCharges(mealCharges);
        response.setExtraItemCharges(extraCharges);
        response.setDailyMessCharges(dailyCharges);
        response.setPreviousBalance(previousBalance);
        response.setTotalBeforeDeductions(totalBeforeDeductions);
        response.setTotalPaymentsReceived(ZERO);
        response.setAmountLeftToPay(grandTotal);
        response.setBillStatus(finalBill.getBillStatus().name());
        response.setPaymentStatus(finalBill.getPaymentStatus().name());

        List<String> notes = new ArrayList<>();
        notes.add("Only meals marked PRESENT have been charged.");
        notes.add("Historical meal prices have been used.");
        notes.add("No absence deduction has been applied.");
        notes.add("Transferred balances have not been counted twice.");
        notes.add("The settlement is saved as a draft for Owner review.");

        response.setNotes(notes);

        return response;
    }

    private BigDecimal calculatePreviousBalance(
            List<MonthlyBill> bills,
            LocalDate beforeDate) {

        BigDecimal total = ZERO;

        for (MonthlyBill bill : bills) {

            if (bill.getBillStatus()
                    != MonthlyBill.BillStatus.CONFIRMED
                    || bill.getBillingEndDate() == null
                    || !bill.getBillingEndDate().isBefore(beforeDate)) {
                continue;
            }

            BillVersion confirmedVersion =
                    billVersionRepository
                            .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                                    bill.getBillId(),
                                    BillVersion.VersionStatus.CONFIRMED)
                            .orElse(null);

            if (confirmedVersion == null
                    || confirmedVersion.getGrandTotal() == null) {
                continue;
            }

            BigDecimal paid =
                    allocationRepository.calculateTotalAllocatedForBill(
                            bill.getBillId());

            if (paid == null) {
                paid = ZERO;
            }

            BigDecimal transferred =
                    balanceTransferRepository
                            .calculateTransferredAmountForSourceBill(
                                    bill.getBillId());

            if (transferred == null) {
                transferred = ZERO;
            }

            BigDecimal balance =
                    confirmedVersion.getGrandTotal()
                            .subtract(paid)
                            .subtract(transferred)
                            .max(ZERO);

            total = total.add(balance);
        }

        return total.setScale(2, RoundingMode.HALF_UP);
    }

    private BillItem createItem(
            BillVersion version,
            BillItem.ItemType itemType,
            String description,
            BigDecimal quantity,
            BigDecimal unitPrice,
            BigDecimal totalAmount,
            LocalDate serviceDate,
            String sourceType,
            Long sourceId) {

        BillItem item = new BillItem();
        item.setBillVersion(version);
        item.setItemType(itemType);
        item.setDescription(description);
        item.setQuantity(quantity);
        item.setUnitPrice(unitPrice);
        item.setTotalAmount(totalAmount);
        item.setServiceDate(serviceDate);
        item.setSourceType(sourceType);
        item.setSourceId(sourceId);

        return item;
    }
}
