
package com.rasoikatta.rasoitrack;

import com.rasoikatta.rasoitrack.dto.GenerateDailyChargesRequest;
import com.rasoikatta.rasoitrack.entity.*;
import com.rasoikatta.rasoitrack.repository.*;
import com.rasoikatta.rasoitrack.service.DailyMessChargeService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DailyMessChargeServiceTests {

    @Mock private UserRepository userRepository;
    @Mock private MonthlyBillRepository monthlyBillRepository;
    @Mock private DailyMessChargeRepository dailyMessChargeRepository;
    @Mock private MessFeeHistoryRepository messFeeHistoryRepository;
    @Mock private CustomerMembershipRepository customerMembershipRepository;
    @Mock private PaymentAllocationRepository paymentAllocationRepository;
    @Mock private BillVersionRepository billVersionRepository;
    @Mock private BillItemRepository billItemRepository;

    @InjectMocks
    private DailyMessChargeService service;

    private User owner() {
        User owner = new User();
        owner.setUserId(10L);
        owner.setEmail("owner@test.com");
        owner.setRole(User.Role.OWNER);
        owner.setAccountStatus(User.AccountStatus.ACTIVE);
        return owner;
    }

    private GenerateDailyChargesRequest request(LocalDate date) {
        GenerateDailyChargesRequest request =
                new GenerateDailyChargesRequest();
        request.setAsOfDate(date);
        return request;
    }

    @Test
    void findFullPaymentDateShouldUseOnlyAmountsAllocatedToThatBill() {
        Payment firstPayment = new Payment();
        firstPayment.setAmountPaid(new BigDecimal("5000.00"));
        firstPayment.setPaymentDate(
                LocalDateTime.of(2026, 12, 20, 10, 0));

        Payment secondPayment = new Payment();
        secondPayment.setAmountPaid(new BigDecimal("6000.00"));
        secondPayment.setPaymentDate(
                LocalDateTime.of(2026, 12, 22, 10, 0));

        PaymentAllocation firstAllocation = new PaymentAllocation();
        firstAllocation.setPayment(firstPayment);
        firstAllocation.setAllocatedAmount(new BigDecimal("1000.00"));

        PaymentAllocation secondAllocation = new PaymentAllocation();
        secondAllocation.setPayment(secondPayment);
        secondAllocation.setAllocatedAmount(new BigDecimal("2000.00"));

        when(paymentAllocationRepository
                .findAllByBill_BillIdOrderByCreatedAtAsc(1L))
                .thenReturn(List.of(firstAllocation, secondAllocation));

        LocalDate fullPaymentDate = ReflectionTestUtils.invokeMethod(
                service,
                "findFullPaymentDate",
                1L,
                new BigDecimal("3000.00"));

        assertEquals(LocalDate.of(2026, 12, 22), fullPaymentDate);
    }

    @Test
    void generateChargesShouldCreateDailyChargesAndDraftBillVersion() {
        LocalDate asOfDate = LocalDate.now();
        LocalDate billingStart = asOfDate.minusDays(29);
        LocalDate billingEnd = asOfDate;
        LocalDate dueDate = asOfDate.minusDays(2);

        User customer = new User();
        ReflectionTestUtils.setField(customer, "userId", 20L);
        customer.setRole(User.Role.CUSTOMER);
        customer.setAccountStatus(User.AccountStatus.ACTIVE);

        MonthlyBill bill = new MonthlyBill();
        ReflectionTestUtils.setField(bill, "billId", 1L);
        bill.setCustomer(customer);
        bill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);
        bill.setBillingStartDate(billingStart);
        bill.setBillingEndDate(billingEnd);
        bill.setDueDate(dueDate);

        BillVersion confirmedVersion = new BillVersion();
        confirmedVersion.setVersionId(1L);
        confirmedVersion.setMonthlyBill(bill);
        confirmedVersion.setVersionNumber(1);
        confirmedVersion.setVersionStatus(
                BillVersion.VersionStatus.CONFIRMED);
        confirmedVersion.setTotalBeforeDeductions(
                new BigDecimal("3000.00"));
        confirmedVersion.setTotalDeductions(BigDecimal.ZERO);
        confirmedVersion.setGrandTotal(new BigDecimal("3000.00"));

        CustomerMembership membership = new CustomerMembership();
        membership.setCustomer(customer);
        membership.setJoiningDate(billingStart);
        membership.setMembershipStatus(
                CustomerMembership.MembershipStatus.ACTIVE);

        MessFeeHistory fee = new MessFeeHistory();
        fee.setMonthlyFee(new BigDecimal("3000.00"));
        fee.setEffectiveFrom(billingStart);

        List<DailyMessCharge> savedCharges = new ArrayList<>();
        List<BillItem> savedItems = new ArrayList<>();

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(bill));

        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        1L, BillVersion.VersionStatus.CONFIRMED))
                .thenReturn(Optional.of(confirmedVersion));

        when(paymentAllocationRepository
                .findAllByBill_BillIdOrderByCreatedAtAsc(1L))
                .thenReturn(List.of());

        when(customerMembershipRepository
                .findMembershipsOverlappingBillingPeriod(
                        20L, billingStart, billingEnd))
                .thenReturn(List.of(membership));

        when(dailyMessChargeRepository
                .existsByBill_BillIdAndChargeDate(eq(1L), any(LocalDate.class)))
                .thenReturn(false);

        when(messFeeHistoryRepository.findApplicableFees(any(LocalDate.class)))
                .thenReturn(List.of(fee));

        when(dailyMessChargeRepository.save(any(DailyMessCharge.class)))
                .thenAnswer(invocation -> {
                    DailyMessCharge charge = invocation.getArgument(0);
                    ReflectionTestUtils.setField(
                            charge, "chargeId",
                            (long) savedCharges.size() + 1);
                    savedCharges.add(charge);
                    return charge;
                });

        when(dailyMessChargeRepository
                .findAllByBill_BillIdOrderByChargeDateAsc(1L))
                .thenAnswer(invocation -> new ArrayList<>(savedCharges));

        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatus(
                        1L, BillVersion.VersionStatus.DRAFT))
                .thenReturn(Optional.empty());

        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdOrderByVersionNumberDesc(1L))
                .thenReturn(Optional.of(confirmedVersion));

        when(billVersionRepository.save(any(BillVersion.class)))
                .thenAnswer(invocation -> {
                    BillVersion version = invocation.getArgument(0);
                    if (version.getVersionId() == null) {
                        version.setVersionId(2L);
                    }
                    return version;
                });

        when(billItemRepository
                .findAllByBillVersion_VersionIdOrderByBillItemIdAsc(1L))
                .thenReturn(List.of());

        when(billItemRepository
                .findAllByBillVersion_VersionIdAndItemType(
                        2L, BillItem.ItemType.DAILY_MESS_CHARGE))
                .thenReturn(List.of());

        when(billItemRepository.save(any(BillItem.class)))
                .thenAnswer(invocation -> {
                    BillItem item = invocation.getArgument(0);
                    savedItems.add(item);
                    return item;
                });

        when(dailyMessChargeRepository.calculateTotalDailyCharges(1L))
                .thenReturn(new BigDecimal("200.00"));

        Map<String, Object> result = service.generateDailyCharges(
                1L, "owner@test.com", request(asOfDate));

        assertEquals(2, result.get("generatedChargeCount"));
        assertEquals(new BigDecimal("200.00"), result.get("newChargesAmount"));
        assertEquals(new BigDecimal("200.00"), result.get("totalDailyCharges"));
        assertEquals(2, result.get("draftVersionNumber"));
        assertEquals(new BigDecimal("3200.00"), result.get("draftGrandTotal"));
        assertEquals("DRAFT", result.get("versionStatus"));
        assertNull(result.get("fullPaymentDate"));

        assertEquals(2, savedCharges.size());
        assertEquals(asOfDate.minusDays(1), savedCharges.get(0).getChargeDate());
        assertEquals(asOfDate, savedCharges.get(1).getChargeDate());
        assertEquals(new BigDecimal("100.00"), savedCharges.get(0).getDailyAmount());
        assertEquals(new BigDecimal("100.00"), savedCharges.get(1).getDailyAmount());

        assertEquals(2, savedItems.size());
        assertTrue(savedItems.stream().allMatch(
                item -> item.getItemType()
                        == BillItem.ItemType.DAILY_MESS_CHARGE));

        verify(dailyMessChargeRepository, times(2))
                .save(any(DailyMessCharge.class));
        verify(billItemRepository, times(2))
                .save(any(BillItem.class));
        verify(billVersionRepository, times(2))
                .save(any(BillVersion.class));
    }

    @Test
    void generateChargesShouldRejectMissingOwner() {
        when(userRepository.findByEmail("missing@test.com"))
                .thenReturn(Optional.empty());

        assertEquals("Owner account not found.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.generateDailyCharges(
                                1L, "missing@test.com", request(null)))
                        .getMessage());
    }

    @Test
    void generateChargesShouldRejectNonOwner() {
        User customer = new User();
        customer.setRole(User.Role.CUSTOMER);
        customer.setAccountStatus(User.AccountStatus.ACTIVE);

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(customer));

        assertEquals(
                "Only an active Owner can generate daily charges.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.generateDailyCharges(
                                1L, "customer@test.com", request(null)))
                        .getMessage());
    }

    @Test
    void generateChargesShouldRejectInactiveOwner() {
        User owner = owner();
        owner.setAccountStatus(User.AccountStatus.INACTIVE);

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner));

        assertEquals(
                "Only an active Owner can generate daily charges.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.generateDailyCharges(
                                1L, "owner@test.com", request(null)))
                        .getMessage());
    }

    @Test
    void generateChargesShouldRejectMissingBill() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));
        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertEquals("Bill not found.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.generateDailyCharges(
                                1L, "owner@test.com", request(null)))
                        .getMessage());
    }

    @Test
    void generateChargesShouldRejectUnconfirmedBill() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        MonthlyBill bill = new MonthlyBill();
        bill.setBillStatus(MonthlyBill.BillStatus.DRAFT);

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(bill));

        assertEquals(
                "Daily charges can only be generated for confirmed bills.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.generateDailyCharges(
                                1L, "owner@test.com", request(null)))
                        .getMessage());
    }

    @Test
    void generateChargesShouldRejectIncompleteBillDates() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        MonthlyBill bill = new MonthlyBill();
        bill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(bill));

        assertEquals("Bill dates are incomplete.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.generateDailyCharges(
                                1L, "owner@test.com", request(null)))
                        .getMessage());
    }

    @Test
    void generateChargesShouldRejectFutureCalculationDate() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        MonthlyBill bill = new MonthlyBill();
        bill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);
        bill.setDueDate(LocalDate.now().minusDays(1));
        bill.setBillingStartDate(LocalDate.now().minusDays(30));
        bill.setBillingEndDate(LocalDate.now().plusDays(10));

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(bill));

        assertEquals(
                "Calculation date cannot be in the future.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.generateDailyCharges(
                                1L,
                                "owner@test.com",
                                request(LocalDate.now().plusDays(1))))
                        .getMessage());
    }
}
