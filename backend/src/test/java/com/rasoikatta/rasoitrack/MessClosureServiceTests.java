
package com.rasoikatta.rasoitrack;

import com.rasoikatta.rasoitrack.dto.CreateMessClosureRequest;
import com.rasoikatta.rasoitrack.entity.MessClosure;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.BillItemRepository;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.CustomerMembershipRepository;
import com.rasoikatta.rasoitrack.repository.MessClosureDeductionRepository;
import com.rasoikatta.rasoitrack.repository.MessClosureRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;
import com.rasoikatta.rasoitrack.service.BrevoEmailService;
import com.rasoikatta.rasoitrack.service.MessClosureService;
import com.rasoikatta.rasoitrack.service.NotificationService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MessClosureServiceTests {

    @Mock
    private MessClosureRepository closureRepository;

    @Mock
    private MessClosureDeductionRepository deductionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CustomerMembershipRepository membershipRepository;

    @Mock
    private MonthlyBillRepository monthlyBillRepository;

    @Mock
    private BillVersionRepository billVersionRepository;

    @Mock
    private BillItemRepository billItemRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private BrevoEmailService brevoEmailService;

    @InjectMocks
    private MessClosureService messClosureService;

    private User activeOwner() {
        User owner = new User();
        owner.setUserId(10L);
        owner.setEmail("owner@test.com");
        owner.setRole(User.Role.OWNER);
        owner.setAccountStatus(User.AccountStatus.ACTIVE);
        return owner;
    }

    private CreateMessClosureRequest request(
            LocalDate startDate,
            LocalDate endDate) {

        CreateMessClosureRequest request = new CreateMessClosureRequest();
        request.setStartDate(startDate);
        request.setEndDate(endDate);
        request.setReason("Maintenance");

        return request;
    }

    @Test
    void createClosureShouldRejectMissingOwner() {
        when(userRepository.findByEmail("missing@test.com"))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> messClosureService.createClosure(
                        request(
                                LocalDate.of(2026, 12, 20),
                                LocalDate.of(2026, 12, 20)),
                        "missing@test.com"));

        assertEquals("Owner account not found.", exception.getMessage());
    }

    @Test
    void createClosureShouldRejectNonOwnerAccount() {
        User customer = new User();
        customer.setEmail("customer@test.com");
        customer.setRole(User.Role.CUSTOMER);
        customer.setAccountStatus(User.AccountStatus.ACTIVE);

        when(userRepository.findByEmail("customer@test.com"))
                .thenReturn(Optional.of(customer));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> messClosureService.createClosure(
                        request(
                                LocalDate.of(2026, 12, 20),
                                LocalDate.of(2026, 12, 20)),
                        "customer@test.com"));

        assertEquals(
                "Only an active Owner can manage mess closures.",
                exception.getMessage());
    }

    @Test
    void createClosureShouldRejectInactiveOwner() {
        User owner = activeOwner();
        owner.setAccountStatus(User.AccountStatus.INACTIVE);

        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> messClosureService.createClosure(
                        request(
                                LocalDate.of(2026, 12, 20),
                                LocalDate.of(2026, 12, 20)),
                        "owner@test.com"));

        assertEquals(
                "Only an active Owner can manage mess closures.",
                exception.getMessage());
    }

    @Test
    void createClosureShouldRejectEndDateBeforeStartDate() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(activeOwner()));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> messClosureService.createClosure(
                        request(
                                LocalDate.of(2026, 12, 22),
                                LocalDate.of(2026, 12, 20)),
                        "owner@test.com"));

        assertEquals(
                "Closure end date cannot be before start date.",
                exception.getMessage());
    }

    @Test
    void createClosureShouldRejectMoreThan31Days() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(activeOwner()));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> messClosureService.createClosure(
                        request(
                                LocalDate.of(2026, 12, 1),
                                LocalDate.of(2027, 1, 1)),
                        "owner@test.com"));

        assertEquals(
                "A single mess closure request cannot exceed 31 days.",
                exception.getMessage());
    }

    @Test
    void createClosureShouldRejectOverlappingActiveClosure() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(activeOwner()));

        MessClosure existingClosure = new MessClosure();
        existingClosure.setStartDate(LocalDate.of(2026, 12, 20));
        existingClosure.setEndDate(LocalDate.of(2026, 12, 22));

        when(closureRepository.findAllByClosureStatusOrderByStartDateAsc(
                MessClosure.ClosureStatus.ACTIVE))
                .thenReturn(List.of(existingClosure));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> messClosureService.createClosure(
                        request(
                                LocalDate.of(2026, 12, 22),
                                LocalDate.of(2026, 12, 24)),
                        "owner@test.com"));

        assertEquals(
                "These dates overlap an existing active mess closure. Check the closure list first.",
                exception.getMessage());
    }

    @Test
    void createClosureShouldRejectWhenNoMembershipCoversClosureDate() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(activeOwner()));

        when(closureRepository.findAllByClosureStatusOrderByStartDateAsc(
                MessClosure.ClosureStatus.ACTIVE))
                .thenReturn(List.of());

        when(closureRepository.saveAndFlush(any(MessClosure.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        User customer = new User();
        customer.setUserId(20L);
        customer.setEmail("customer@test.com");
        customer.setRole(User.Role.CUSTOMER);
        customer.setAccountStatus(User.AccountStatus.ACTIVE);

        when(userRepository.findAllByRole(User.Role.CUSTOMER))
                .thenReturn(List.of(customer));

        when(membershipRepository
                .findAllByCustomer_UserIdOrderByJoiningDateDesc(20L))
                .thenReturn(List.of());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> messClosureService.createClosure(
                        request(
                                LocalDate.of(2026, 12, 20),
                                LocalDate.of(2026, 12, 20)),
                        "owner@test.com"));

        assertEquals(
                "No active customer membership covers the selected closure date or dates.",
                exception.getMessage());
    }
}
