
package com.rasoikatta.rasoitrack;

import com.rasoikatta.rasoitrack.dto.GenerateFinalSettlementRequest;
import com.rasoikatta.rasoitrack.dto.FinalSettlementResponse;
import com.rasoikatta.rasoitrack.entity.*;
import com.rasoikatta.rasoitrack.repository.*;
import com.rasoikatta.rasoitrack.service.FinalSettlementService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FinalSettlementServiceTests {

    @Mock private UserRepository userRepository;
    @Mock private CustomerMembershipRepository membershipRepository;
    @Mock private MonthlyBillRepository monthlyBillRepository;
    @Mock private BillVersionRepository billVersionRepository;
    @Mock private BillItemRepository billItemRepository;
    @Mock private MealAttendanceRepository attendanceRepository;
    @Mock private MealPriceRepository mealPriceRepository;
    @Mock private ExtraOrderRepository extraOrderRepository;
    @Mock private DailyMessChargeRepository dailyChargeRepository;
    @Mock private PaymentAllocationRepository allocationRepository;
    @Mock private BillBalanceTransferRepository balanceTransferRepository;

    @InjectMocks
    private FinalSettlementService service;

    private User owner;
    private User customer;
    private CustomerMembership membership;
    private GenerateFinalSettlementRequest request;

    private final LocalDate joiningDate = LocalDate.of(2026, 12, 1);
    private final LocalDate leavingDate = LocalDate.of(2026, 12, 10);

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setUserId(10L);
        owner.setEmail("owner@example.com");
        owner.setRole(User.Role.OWNER);
        owner.setAccountStatus(User.AccountStatus.ACTIVE);

        customer = new User();
        customer.setUserId(20L);
        customer.setEmail("customer@example.com");
        customer.setRole(User.Role.CUSTOMER);
        customer.setAccountStatus(User.AccountStatus.ACTIVE);

        membership = new CustomerMembership();
        membership.setMembershipId(30L);
        membership.setCustomer(customer);
        membership.setJoiningDate(joiningDate);
        membership.setLeavingDate(leavingDate);
        membership.setMembershipStatus(
                CustomerMembership.MembershipStatus.ENDED);

        request = new GenerateFinalSettlementRequest();
        request.setMembershipId(30L);
        request.setRemarks("Final settlement test");

        when(userRepository.findByEmail("owner@example.com"))
                .thenReturn(Optional.of(owner));
      lenient().when(userRepository.findById(20L))
        .thenReturn(Optional.of(customer));
lenient().when(membershipRepository.findById(30L))
        .thenReturn(Optional.of(membership));
    }

    private void prepareEmptyBillHistory() {
        when(monthlyBillRepository
                .findAllByCustomer_UserIdOrderByBillingStartDateDesc(20L))
                .thenReturn(List.of());

        when(attendanceRepository
                .findAllByCustomer_UserIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                        eq(20L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());

        when(extraOrderRepository
                .findAllByCustomer_UserIdAndOrderDateGreaterThanEqualAndOrderDateLessThanOrderByOrderDateAsc(
                        eq(20L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of());

        when(dailyChargeRepository
                .findAllByCustomerIdAndChargeDateBetweenOrderByChargeDateAsc(
                        eq(20L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of());
    }

    @Test
    void shouldRejectWhenOwnerAccountDoesNotExist() {
        when(userRepository.findByEmail("owner@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.generateFinalSettlement(
                        20L, request, "owner@example.com"));
    }

    @Test
    void shouldRejectInactiveOwner() {
        owner.setAccountStatus(User.AccountStatus.INACTIVE);

        assertThrows(IllegalArgumentException.class,
                () -> service.generateFinalSettlement(
                        20L, request, "owner@example.com"));
    }

    @Test
    void shouldRejectNonOwnerAccount() {
        owner.setRole(User.Role.CUSTOMER);

        assertThrows(IllegalArgumentException.class,
                () -> service.generateFinalSettlement(
                        20L, request, "owner@example.com"));
    }

    @Test
    void shouldRejectWhenMembershipHasNotEnded() {
        membership.setMembershipStatus(
                CustomerMembership.MembershipStatus.ACTIVE);
        membership.setLeavingDate(null);

        assertThrows(IllegalArgumentException.class,
                () -> service.generateFinalSettlement(
                        20L, request, "owner@example.com"));
    }

    @Test
    void shouldRejectDraftMonthlyBillOverlappingSettlementPeriod() {
        MonthlyBill draftBill = new MonthlyBill();
        draftBill.setBillType(MonthlyBill.BillType.MONTHLY);
        draftBill.setBillStatus(MonthlyBill.BillStatus.DRAFT);
        draftBill.setBillingStartDate(LocalDate.of(2026, 12, 5));
        draftBill.setBillingEndDate(LocalDate.of(2027, 1, 4));

        when(monthlyBillRepository
                .findAllByCustomer_UserIdOrderByBillingStartDateDesc(20L))
                .thenReturn(List.of(draftBill));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.generateFinalSettlement(
                        20L, request, "owner@example.com"));

        assertTrue(exception.getMessage().contains("draft"));
        verify(monthlyBillRepository, never()).save(any());
    }

    @Test
    void shouldRejectConfirmedMonthlyBillCoveringLeavingDate() {
        MonthlyBill confirmedBill = new MonthlyBill();
        confirmedBill.setBillType(MonthlyBill.BillType.MONTHLY);
        confirmedBill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);
        confirmedBill.setBillingStartDate(LocalDate.of(2026, 12, 1));
        confirmedBill.setBillingEndDate(LocalDate.of(2026, 12, 19));

        when(monthlyBillRepository
                .findAllByCustomer_UserIdOrderByBillingStartDateDesc(20L))
                .thenReturn(List.of(confirmedBill));

        assertThrows(IllegalArgumentException.class,
                () -> service.generateFinalSettlement(
                        20L, request, "owner@example.com"));

        verify(monthlyBillRepository, never()).save(any());
    }

    @Test
    void shouldCreateZeroAmountDraftWhenThereAreNoCharges() {
        prepareEmptyBillHistory();

        when(monthlyBillRepository.save(any(MonthlyBill.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(billVersionRepository.save(any(BillVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        FinalSettlementResponse response =
                service.generateFinalSettlement(
                        20L, request, "owner@example.com");

        assertEquals(0, response.getMealCharges().compareTo(BigDecimal.ZERO));
        assertEquals(0, response.getExtraItemCharges().compareTo(BigDecimal.ZERO));
        assertEquals(0, response.getDailyMessCharges().compareTo(BigDecimal.ZERO));
        assertEquals(0, response.getPreviousBalance().compareTo(BigDecimal.ZERO));
        assertEquals(0, response.getTotalBeforeDeductions().compareTo(BigDecimal.ZERO));
        assertEquals(0, response.getAmountLeftToPay().compareTo(BigDecimal.ZERO));

        assertEquals("DRAFT", response.getBillStatus());
        assertEquals("PENDING", response.getPaymentStatus());

        ArgumentCaptor<BillVersion> versionCaptor =
                ArgumentCaptor.forClass(BillVersion.class);

        verify(billVersionRepository).save(versionCaptor.capture());

        assertEquals(
                BillVersion.VersionStatus.DRAFT,
                versionCaptor.getValue().getVersionStatus());

        assertEquals(
                0,
                versionCaptor.getValue().getTotalDeductions()
                        .compareTo(BigDecimal.ZERO));
    }

    @Test
    void shouldCalculateHistoricalMealsExtrasDailyChargesAndTransferredBalance() {
        MonthlyBill previousBill = new MonthlyBill();
        ReflectionTestUtils.setField(previousBill, "billId", 100L);

        previousBill.setCustomer(customer);
        previousBill.setBillType(MonthlyBill.BillType.MONTHLY);
        previousBill.setBillStatus(MonthlyBill.BillStatus.CONFIRMED);
        previousBill.setBillingStartDate(
                LocalDate.of(2026, 11, 1));
        previousBill.setBillingEndDate(
                LocalDate.of(2026, 11, 30));

        when(monthlyBillRepository
                .findAllByCustomer_UserIdOrderByBillingStartDateDesc(20L))
                .thenReturn(List.of(previousBill));

        BillVersion previousVersion = new BillVersion();
        previousVersion.setGrandTotal(new BigDecimal("1000.00"));

        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                        100L, BillVersion.VersionStatus.CONFIRMED))
                .thenReturn(Optional.of(previousVersion));

        when(allocationRepository.calculateTotalAllocatedForBill(100L))
                .thenReturn(new BigDecimal("200.00"));

        when(balanceTransferRepository
                .calculateTransferredAmountForSourceBill(100L))
                .thenReturn(new BigDecimal("300.00"));

        MealAttendance present = new MealAttendance();
        ReflectionTestUtils.setField(present, "attendanceId", 501L);
        present.setAttendanceDate(LocalDate.of(2026, 12, 3));
        present.setMealType(MealAttendance.MealType.BREAKFAST);
        present.setAttendanceStatus(
                MealAttendance.AttendanceStatus.PRESENT);

        MealAttendance missed = new MealAttendance();
        ReflectionTestUtils.setField(missed, "attendanceId", 502L);
        missed.setAttendanceDate(LocalDate.of(2026, 12, 4));
        missed.setMealType(MealAttendance.MealType.LUNCH);
        missed.setAttendanceStatus(
                MealAttendance.AttendanceStatus.MISSED);

        when(attendanceRepository
                .findAllByCustomer_UserIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                        20L, joiningDate, leavingDate))
                .thenReturn(List.of(present, missed));

        MealPrice historicalPrice = new MealPrice();
        historicalPrice.setMealType(MealPrice.MealType.BREAKFAST);
        historicalPrice.setPrice(new BigDecimal("30.00"));
        historicalPrice.setEffectiveFrom(
                LocalDate.of(2026, 11, 1));

        when(mealPriceRepository.findApplicablePrices(
                MealPrice.MealType.BREAKFAST,
                LocalDate.of(2026, 12, 3)))
                .thenReturn(List.of(historicalPrice));

        ExtraOrder extra = new ExtraOrder();
        ReflectionTestUtils.setField(extra, "orderId", 601L);
        extra.setItemName("Tea");
        extra.setQuantity(1);
        extra.setUnitPrice(new BigDecimal("50.00"));
        extra.setTotalAmount(new BigDecimal("50.00"));
        extra.setOrderDate(
                LocalDateTime.of(2026, 12, 9, 10, 0));

        when(extraOrderRepository
                .findAllByCustomer_UserIdAndOrderDateGreaterThanEqualAndOrderDateLessThanOrderByOrderDateAsc(
                        eq(20L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(extra));

        DailyMessCharge beforeLeaving = new DailyMessCharge();
        beforeLeaving.setChargeId(701L);
        beforeLeaving.setChargeDate(LocalDate.of(2026, 12, 8));
        beforeLeaving.setDailyAmount(new BigDecimal("20.00"));

        DailyMessCharge onLeavingDate = new DailyMessCharge();
        onLeavingDate.setChargeId(702L);
        onLeavingDate.setChargeDate(leavingDate);
        onLeavingDate.setDailyAmount(new BigDecimal("99.00"));

        when(dailyChargeRepository
                .findAllByCustomerIdAndChargeDateBetweenOrderByChargeDateAsc(
                        20L, joiningDate, leavingDate))
                .thenReturn(List.of(beforeLeaving, onLeavingDate));

        when(billItemRepository.existsBySourceTypeAndSourceId(
                "DAILY_MESS_CHARGE", 701L)).thenReturn(false);

        when(billItemRepository.existsBySourceTypeAndSourceId(
                "DAILY_MESS_CHARGE", 702L)).thenReturn(false);

        when(monthlyBillRepository.save(any(MonthlyBill.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(billVersionRepository.save(any(BillVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(billItemRepository.save(any(BillItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        FinalSettlementResponse response =
                service.generateFinalSettlement(
                        20L, request, "owner@example.com");

        // Only the PRESENT meal is charged: ₹30.
        assertEquals(0,
                response.getMealCharges().compareTo(
                        new BigDecimal("30.00")));

        // Extra order: ₹50.
        assertEquals(0,
                response.getExtraItemCharges().compareTo(
                        new BigDecimal("50.00")));

        // Only the charge before the leaving date: ₹20.
        assertEquals(0,
                response.getDailyMessCharges().compareTo(
                        new BigDecimal("20.00")));

        // ₹1,000 - ₹200 allocated payments - ₹300 transferred = ₹500.
        assertEquals(0,
                response.getPreviousBalance().compareTo(
                        new BigDecimal("500.00")));

        // ₹30 + ₹50 + ₹20 + ₹500 = ₹600.
        assertEquals(0,
                response.getTotalBeforeDeductions().compareTo(
                        new BigDecimal("600.00")));

        assertEquals(0,
                response.getAmountLeftToPay().compareTo(
                        new BigDecimal("600.00")));

        assertEquals(0,
                response.getTotalPaymentsReceived().compareTo(
                        BigDecimal.ZERO));

        ArgumentCaptor<BillItem> itemCaptor =
                ArgumentCaptor.forClass(BillItem.class);

        verify(billItemRepository, times(4))
                .save(itemCaptor.capture());

        List<BillItem> savedItems = itemCaptor.getAllValues();

        assertTrue(savedItems.stream().anyMatch(item ->
                item.getItemType() == BillItem.ItemType.MEAL_CHARGE));

        assertTrue(savedItems.stream().anyMatch(item ->
                item.getItemType() == BillItem.ItemType.EXTRA_ITEM));

        assertTrue(savedItems.stream().anyMatch(item ->
                item.getItemType() == BillItem.ItemType.DAILY_MESS_CHARGE));

        assertTrue(savedItems.stream().anyMatch(item ->
                item.getItemType() == BillItem.ItemType.PREVIOUS_BALANCE));

        assertFalse(savedItems.stream().anyMatch(item ->
                leavingDate.equals(item.getServiceDate())));

        assertEquals("DRAFT", response.getBillStatus());
        assertEquals("PENDING", response.getPaymentStatus());
    }
}
