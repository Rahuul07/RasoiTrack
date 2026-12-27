
package com.rasoikatta.rasoitrack;

import com.rasoikatta.rasoitrack.dto.GenerateDailyChargesRequest;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.*;
import com.rasoikatta.rasoitrack.service.DailyMessChargeService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DailyMessChargeServiceTests {

    @Mock private UserRepository userRepository;
    @Mock private MonthlyBillRepository monthlyBillRepository;
    @Mock private DailyMessChargeRepository dailyMessChargeRepository;
    @Mock private MessFeeHistoryRepository messFeeHistoryRepository;
    @Mock private CustomerMembershipRepository customerMembershipRepository;
    @Mock private PaymentRepository paymentRepository;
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
