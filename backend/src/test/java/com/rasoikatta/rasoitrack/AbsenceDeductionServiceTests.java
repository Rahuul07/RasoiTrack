
package com.rasoikatta.rasoitrack;

import com.rasoikatta.rasoitrack.entity.CustomerAbsenceRequest;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.BillItemRepository;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.CustomerAbsenceRequestRepository;
import com.rasoikatta.rasoitrack.repository.CustomerMembershipRepository;
import com.rasoikatta.rasoitrack.repository.MealAttendanceRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;
import com.rasoikatta.rasoitrack.service.AbsenceDeductionService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AbsenceDeductionServiceTests {

    @Mock
    private CustomerAbsenceRequestRepository absenceRepository;

    @Mock
    private MealAttendanceRepository attendanceRepository;

    @Mock
    private MonthlyBillRepository monthlyBillRepository;

    @Mock
    private BillVersionRepository billVersionRepository;

    @Mock
    private BillItemRepository billItemRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CustomerMembershipRepository membershipRepository;

    private AbsenceDeductionService service;

    @BeforeEach
    void setUp() {
        service = new AbsenceDeductionService(
                absenceRepository,
                attendanceRepository,
                monthlyBillRepository,
                billVersionRepository,
                billItemRepository,
                userRepository,
                membershipRepository
        );
    }

    private User createUser(
            Long id,
            User.Role role,
            User.AccountStatus status
    ) {
        User user = new User();
        user.setUserId(id);
        user.setFullName("Test User");
        user.setEmail("test@example.com");
        user.setRole(role);
        user.setAccountStatus(status);
        return user;
    }

    private CustomerAbsenceRequest createRequest(
            CustomerAbsenceRequest.RequestStatus requestStatus,
            CustomerAbsenceRequest.DeductionStatus deductionStatus,
            LocalDate startDate,
            LocalDate endDate
    ) {
        CustomerAbsenceRequest request = new CustomerAbsenceRequest();
        request.setCustomer(createUser(
                20L,
                User.Role.CUSTOMER,
                User.AccountStatus.ACTIVE
        ));
        request.setStartDate(startDate);
        request.setEndDate(endDate);
        request.setRequestStatus(requestStatus);
        request.setDeductionStatus(deductionStatus);
        return request;
    }

    private void mockActiveOwner() {
        User owner = createUser(
                10L,
                User.Role.OWNER,
                User.AccountStatus.ACTIVE
        );

        when(userRepository.findByEmail("owner@example.com"))
                .thenReturn(Optional.of(owner));
    }

    @Test
    void shouldRejectWhenOwnerDoesNotExist() {
        when(userRepository.findByEmail("missing@example.com"))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.evaluateRequest(1L, "missing@example.com")
        );

        assertEquals("Owner account not found.", exception.getMessage());

        verifyNoInteractions(absenceRepository);
    }

    @Test
    void shouldRejectWhenUserIsNotAnActiveOwner() {
        User customer = createUser(
                20L,
                User.Role.CUSTOMER,
                User.AccountStatus.ACTIVE
        );

        when(userRepository.findByEmail("owner@example.com"))
                .thenReturn(Optional.of(customer));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.evaluateRequest(1L, "owner@example.com")
        );

        assertEquals(
                "Only an active Owner can evaluate absence deductions.",
                exception.getMessage()
        );

        verifyNoInteractions(absenceRepository);
    }

    @Test
    void shouldRejectWhenAbsenceRequestDoesNotExist() {
        mockActiveOwner();

        when(absenceRepository.findById(1L))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.evaluateRequest(1L, "owner@example.com")
        );

        assertEquals("Absence request not found.", exception.getMessage());
    }

    @Test
    void shouldRejectWhenRequestIsNotApproved() {
        mockActiveOwner();

        CustomerAbsenceRequest request = createRequest(
                CustomerAbsenceRequest.RequestStatus.PENDING,
                CustomerAbsenceRequest.DeductionStatus.PENDING,
                LocalDate.of(2020, 1, 1),
                LocalDate.of(2020, 1, 3)
        );

        when(absenceRepository.findById(1L))
                .thenReturn(Optional.of(request));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.evaluateRequest(1L, "owner@example.com")
        );

        assertEquals(
                "Only approved absence requests can be evaluated.",
                exception.getMessage()
        );

        verifyNoInteractions(membershipRepository);
    }

    @Test
    void shouldRejectWhenRequestWasAlreadyEvaluated() {
        mockActiveOwner();

        CustomerAbsenceRequest request = createRequest(
                CustomerAbsenceRequest.RequestStatus.APPROVED,
                CustomerAbsenceRequest.DeductionStatus.NOT_ELIGIBLE,
                LocalDate.of(2020, 1, 1),
                LocalDate.of(2020, 1, 3)
        );

        when(absenceRepository.findById(1L))
                .thenReturn(Optional.of(request));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.evaluateRequest(1L, "owner@example.com")
        );

        assertEquals(
                "This absence request has already been evaluated.",
                exception.getMessage()
        );

        verifyNoInteractions(membershipRepository);
    }

    @Test
    void shouldRejectWhenCompleteAbsencePeriodHasNotPassed() {
        mockActiveOwner();

        LocalDate tomorrow = LocalDate.now(
                java.time.ZoneId.of("Asia/Kolkata")
        ).plusDays(1);

        CustomerAbsenceRequest request = createRequest(
                CustomerAbsenceRequest.RequestStatus.APPROVED,
                CustomerAbsenceRequest.DeductionStatus.PENDING,
                tomorrow,
                tomorrow.plusDays(2)
        );

        when(absenceRepository.findById(1L))
                .thenReturn(Optional.of(request));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.evaluateRequest(1L, "owner@example.com")
        );

        assertEquals(
                "The complete absence period must pass before evaluation.",
                exception.getMessage()
        );

        verifyNoInteractions(membershipRepository);
    }

    @Test
    void shouldMarkRequestNotEligibleWhenMembershipDoesNotCoverPeriod() {
        mockActiveOwner();

        CustomerAbsenceRequest request = createRequest(
                CustomerAbsenceRequest.RequestStatus.APPROVED,
                CustomerAbsenceRequest.DeductionStatus.PENDING,
                LocalDate.of(2020, 1, 1),
                LocalDate.of(2020, 1, 3)
        );

        when(absenceRepository.findById(1L))
                .thenReturn(Optional.of(request));

        when(membershipRepository
                .findAllByCustomer_UserIdOrderByJoiningDateDesc(20L))
                .thenReturn(java.util.Collections.emptyList());

        var response = service.evaluateRequest(
                1L,
                "owner@example.com"
        );

        assertEquals("NOT_ELIGIBLE", response.getDeductionStatus());
        assertEquals(0, response.getDeductionAmount().compareTo(
                java.math.BigDecimal.ZERO
        ));
        assertEquals(
                CustomerAbsenceRequest.DeductionStatus.NOT_ELIGIBLE,
                request.getDeductionStatus()
        );

        verify(absenceRepository).save(request);
        verifyNoInteractions(attendanceRepository);
        verifyNoInteractions(monthlyBillRepository);
    }
}
