
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.BillItemResponse;
import com.rasoikatta.rasoitrack.dto.GenerateMonthlyBillRequest;
import com.rasoikatta.rasoitrack.dto.MonthlyBillResponse;
import com.rasoikatta.rasoitrack.entity.*;
import com.rasoikatta.rasoitrack.repository.*;

import jakarta.persistence.EntityManager;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class MonthlyBillService {

    private final UserRepository userRepository;
    private final MonthlyBillRepository monthlyBillRepository;
    private final BillVersionRepository billVersionRepository;
    private final BillItemRepository billItemRepository;
    private final CustomerMembershipRepository membershipRepository;
    private final MessFeeHistoryRepository messFeeHistoryRepository;
    private final ExtraOrderRepository extraOrderRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentAllocationRepository paymentAllocationRepository;
    private final BillBalanceTransferRepository balanceTransferRepository;
    private final EntityManager entityManager;
    private final MessClosureService messClosureService;

    public MonthlyBillService(
            UserRepository userRepository,
            MonthlyBillRepository monthlyBillRepository,
            BillVersionRepository billVersionRepository,
            BillItemRepository billItemRepository,
            CustomerMembershipRepository membershipRepository,
            MessFeeHistoryRepository messFeeHistoryRepository,
            ExtraOrderRepository extraOrderRepository,
            PaymentRepository paymentRepository,
            PaymentAllocationRepository paymentAllocationRepository,
            BillBalanceTransferRepository balanceTransferRepository,
            EntityManager entityManager,
            MessClosureService messClosureService) {

        this.userRepository = userRepository;
        this.monthlyBillRepository = monthlyBillRepository;
        this.billVersionRepository = billVersionRepository;
        this.billItemRepository = billItemRepository;
        this.membershipRepository = membershipRepository;
        this.messFeeHistoryRepository = messFeeHistoryRepository;
        this.extraOrderRepository = extraOrderRepository;
        this.paymentRepository = paymentRepository;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.balanceTransferRepository = balanceTransferRepository;
        this.entityManager = entityManager;
        this.messClosureService = messClosureService;
    }

    @Transactional
    public MonthlyBillResponse generateMonthlyBill(
            GenerateMonthlyBillRequest request) {

        Long customerId = request.getCustomerId();
        LocalDate startDate = request.getBillingStartDate();
        LocalDate endDate = request.getBillingEndDate();
        LocalDate dueDate = request.getDueDate();

        if (customerId == null || startDate == null
                || endDate == null || dueDate == null) {
            throw new IllegalArgumentException(
                    "Customer, billing dates and due date are required.");
        }

        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException(
                    "Billing end date cannot be before start date.");
        }

        if (dueDate.isBefore(endDate)) {
            throw new IllegalArgumentException(
                    "Payment due date cannot be before the billing end date.");
        }

        User customer = userRepository.findById(customerId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Customer not found."));

        if (customer.getRole() != User.Role.CUSTOMER) {
            throw new IllegalArgumentException(
                    "Bills can only be generated for customers.");
        }

        if (customer.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new IllegalArgumentException(
                    "This customer account is inactive.");
        }

        List<CustomerMembership> memberships =
                membershipRepository.findMembershipsOverlappingBillingPeriod(
                        customerId, startDate, endDate);

        boolean membershipCoversPeriod = memberships.stream()
                .anyMatch(membership ->
                        !membership.getJoiningDate().isAfter(startDate)
                        && (membership.getLeavingDate() == null
                        || !membership.getLeavingDate().isBefore(endDate)));

        if (!membershipCoversPeriod) {
            throw new IllegalArgumentException(
                    "No customer membership covers the complete billing period.");
        }

        List<MonthlyBill> existingBills =
                monthlyBillRepository
                        .findAllByCustomer_UserIdOrderByBillingStartDateDesc(
                                customerId);

        boolean overlappingBill = existingBills.stream()
                .filter(bill ->
                        bill.getBillType() == MonthlyBill.BillType.MONTHLY)
                .filter(bill ->
                        bill.getBillStatus() != MonthlyBill.BillStatus.VOID)
                .anyMatch(bill ->
                        bill.getBillingEndDate() == null
                        || (!startDate.isAfter(bill.getBillingEndDate())
                        && !endDate.isBefore(bill.getBillingStartDate())));

        if (overlappingBill) {
            throw new IllegalArgumentException(
                    "A monthly bill already exists for an overlapping billing period.");
        }

        List<MessFeeHistory> applicableFees =
                messFeeHistoryRepository.findApplicableFees(startDate);

        if (applicableFees.isEmpty()) {
            throw new IllegalArgumentException(
                    "No monthly mess fee is configured for the billing start date.");
        }

        if (applicableFees.size() > 1) {
            throw new IllegalArgumentException(
                    "Multiple monthly fee records apply to the billing start date. "
                    + "Please correct the fee history.");
        }

        BigDecimal monthlyFee = applicableFees.get(0).getMonthlyFee();

        if (monthlyFee == null || monthlyFee.signum() <= 0) {
            throw new IllegalArgumentException(
                    "The applicable monthly fee must be greater than zero.");
        }

        MonthlyBill bill = new MonthlyBill();

        bill.setCustomer(customer);
        bill.setBillType(MonthlyBill.BillType.MONTHLY);
        bill.setBillingStartDate(startDate);
        bill.setBillingEndDate(endDate);
        bill.setMonthlyFee(monthlyFee);
        bill.setDueDate(dueDate);
        bill.setPaymentStatus(MonthlyBill.PaymentStatus.PENDING);
        bill.setBillStatus(MonthlyBill.BillStatus.DRAFT);
        bill.setRemarks(request.getRemarks());

        bill = monthlyBillRepository.saveAndFlush(bill);

        entityManager.createNativeQuery("""
                UPDATE monthly_bills
                SET created_at = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP
                WHERE bill_id = :billId
                """)
                .setParameter("billId", bill.getBillId())
                .executeUpdate();

        entityManager.refresh(bill);

        BillVersion version = new BillVersion();

        version.setMonthlyBill(bill);
        version.setVersionNumber(1);
        version.setVersionStatus(BillVersion.VersionStatus.DRAFT);
        version.setTotalBeforeDeductions(BigDecimal.ZERO);
        version.setTotalDeductions(BigDecimal.ZERO);
        version.setGrandTotal(BigDecimal.ZERO);
        version.setChangeReason("Initial monthly bill draft");

        version = billVersionRepository.save(version);

        List<BillItem> billItems = new ArrayList<>();

        BillItem monthlyFeeItem = new BillItem();

        monthlyFeeItem.setBillVersion(version);
        monthlyFeeItem.setItemType(BillItem.ItemType.MONTHLY_FEE);
        monthlyFeeItem.setDescription("Monthly mess fee");
        monthlyFeeItem.setQuantity(BigDecimal.ONE);
        monthlyFeeItem.setUnitPrice(monthlyFee);
        monthlyFeeItem.setTotalAmount(monthlyFee);
        monthlyFeeItem.setServiceDate(startDate);

        billItems.add(monthlyFeeItem);

        // Add eligible previous balances to this draft.
        // The actual transfer is created only when this bill is confirmed.
        for (MonthlyBill previousBill : existingBills) {

            if (previousBill.getBillStatus()
                    != MonthlyBill.BillStatus.CONFIRMED) {
                continue;
            }

            if (previousBill.getBillingEndDate() == null
                    || !previousBill.getBillingEndDate().isBefore(startDate)) {
                continue;
            }

            if (balanceTransferRepository.existsBySourceBill_BillId(
                    previousBill.getBillId())) {
                continue;
            }

            BillVersion previousConfirmedVersion =
                    billVersionRepository
                            .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                                    previousBill.getBillId(),
                                    BillVersion.VersionStatus.CONFIRMED)
                            .orElse(null);

            if (previousConfirmedVersion == null
                    || previousConfirmedVersion.getGrandTotal() == null) {
                continue;
            }

            BigDecimal allocated =
                    paymentAllocationRepository.calculateTotalAllocatedForBill(
                            previousBill.getBillId());

            if (allocated == null) {
                allocated = BigDecimal.ZERO;
            }

            BigDecimal transferred =
                    balanceTransferRepository
                            .calculateTransferredAmountForSourceBill(
                                    previousBill.getBillId());

            if (transferred == null) {
                transferred = BigDecimal.ZERO;
            }

            BigDecimal previousBalance =
                    previousConfirmedVersion.getGrandTotal()
                            .subtract(allocated)
                            .subtract(transferred)
                            .max(BigDecimal.ZERO);

            if (previousBalance.signum() <= 0) {
                continue;
            }

            BillItem previousBalanceItem = new BillItem();

            previousBalanceItem.setBillVersion(version);
            previousBalanceItem.setItemType(
                    BillItem.ItemType.PREVIOUS_BALANCE);
            previousBalanceItem.setDescription(
                    "Previous balance from Bill #"
                            + previousBill.getBillId());
            previousBalanceItem.setQuantity(BigDecimal.ONE);
            previousBalanceItem.setUnitPrice(previousBalance);
            previousBalanceItem.setTotalAmount(previousBalance);
            previousBalanceItem.setServiceDate(startDate);
            previousBalanceItem.setSourceType("PREVIOUS_BILL");
            previousBalanceItem.setSourceId(previousBill.getBillId());

            billItems.add(previousBalanceItem);
        }

        LocalDateTime periodStart = startDate.atStartOfDay();
        LocalDateTime periodEnd = endDate.plusDays(1).atStartOfDay();

        List<ExtraOrder> extraOrders =
                extraOrderRepository
                        .findAllByCustomer_UserIdAndOrderDateGreaterThanEqualAndOrderDateLessThanOrderByOrderDateAsc(
                                customerId, periodStart, periodEnd);

        for (ExtraOrder order : extraOrders) {

            if (order.getTotalAmount() == null
                    || order.getTotalAmount().signum() < 0) {
                throw new IllegalArgumentException(
                        "Invalid extra order amount for order "
                                + order.getOrderId());
            }

            BillItem extraItem = new BillItem();

            extraItem.setBillVersion(version);
            extraItem.setItemType(BillItem.ItemType.EXTRA_ITEM);
            extraItem.setDescription(order.getItemName());
            extraItem.setQuantity(
                    BigDecimal.valueOf(order.getQuantity()));
            extraItem.setUnitPrice(order.getUnitPrice());
            extraItem.setTotalAmount(order.getTotalAmount());
            extraItem.setServiceDate(order.getOrderDate().toLocalDate());
            extraItem.setSourceType("EXTRA_ORDER");
            extraItem.setSourceId(order.getOrderId());

            billItems.add(extraItem);
        }

        billItems = billItemRepository.saveAll(billItems);

        BigDecimal totalBeforeDeductions = billItems.stream()
                .map(BillItem::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        version.setTotalBeforeDeductions(totalBeforeDeductions);
        version.setTotalDeductions(BigDecimal.ZERO);
        version.setGrandTotal(totalBeforeDeductions);

        billVersionRepository.save(version);

        // Apply any previously pending full-day mess-closure deductions
        // now that this customer has a suitable DRAFT monthly bill.
        messClosureService.processPendingForCustomer(customerId);

        version = billVersionRepository.findById(version.getVersionId())
                .orElse(version);
        billItems = billItemRepository
                .findAllByBillVersion_VersionIdOrderByBillItemIdAsc(
                        version.getVersionId());

        return buildResponse(bill, version, billItems);
    }

    private MonthlyBillResponse buildResponse(
            MonthlyBill bill,
            BillVersion version,
            List<BillItem> billItems) {

        MonthlyBillResponse response = new MonthlyBillResponse();

        response.setBillId(bill.getBillId());
        response.setCustomerId(bill.getCustomer().getUserId());
        response.setCustomerName(bill.getCustomer().getFullName());

        response.setBillType(bill.getBillType().name());
        response.setBillingStartDate(bill.getBillingStartDate());
        response.setBillingEndDate(bill.getBillingEndDate());
        response.setDueDate(bill.getDueDate());

        response.setMonthlyFee(bill.getMonthlyFee());
        response.setTotalBeforeDeductions(
                version.getTotalBeforeDeductions());
        response.setTotalDeductions(version.getTotalDeductions());
        response.setGrandTotal(version.getGrandTotal());

        BigDecimal paymentsReceived =
                paymentRepository.calculateTotalPaymentsForBill(
                        bill.getBillId());

        if (paymentsReceived == null) {
            paymentsReceived = BigDecimal.ZERO;
        }

        response.setTotalPaymentsReceived(paymentsReceived);

        BigDecimal amountLeft = version.getGrandTotal()
                .subtract(paymentsReceived)
                .max(BigDecimal.ZERO);

        response.setAmountLeftToPay(amountLeft);

        response.setPaymentStatus(bill.getPaymentStatus().name());
        response.setBillStatus(bill.getBillStatus().name());
        response.setVersionNumber(version.getVersionNumber());

        List<BillItemResponse> itemResponses = billItems.stream()
                .map(item -> {
                    BillItemResponse itemResponse =
                            new BillItemResponse();

                    itemResponse.setBillItemId(item.getBillItemId());
                    itemResponse.setItemType(item.getItemType().name());
                    itemResponse.setDescription(item.getDescription());
                    itemResponse.setQuantity(item.getQuantity());
                    itemResponse.setUnitPrice(item.getUnitPrice());
                    itemResponse.setTotalAmount(item.getTotalAmount());
                    itemResponse.setServiceDate(item.getServiceDate());

                    return itemResponse;
                })
                .toList();

        response.setItems(itemResponses);
        response.setRemarks(bill.getRemarks());
        response.setCreatedAt(bill.getCreatedAt());

        return response;
    }
}
