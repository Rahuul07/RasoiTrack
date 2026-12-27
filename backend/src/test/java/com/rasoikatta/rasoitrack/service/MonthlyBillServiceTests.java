
package com.rasoikatta.rasoitrack.service;

import com.rasoikatta.rasoitrack.dto.GenerateMonthlyBillRequest;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.*;

import jakarta.persistence.EntityManager;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MonthlyBillServiceTests {

    @Mock
    private UserRepository userRepository;

    @Mock
    private MonthlyBillRepository monthlyBillRepository;

    @Mock
    private BillVersionRepository billVersionRepository;

    @Mock
    private BillItemRepository billItemRepository;

    @Mock
    private CustomerMembershipRepository membershipRepository;

    @Mock
    private MessFeeHistoryRepository messFeeHistoryRepository;

    @Mock
    private ExtraOrderRepository extraOrderRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentAllocationRepository paymentAllocationRepository;

    @Mock
    private BillBalanceTransferRepository balanceTransferRepository;

    @Mock
    private EntityManager entityManager;

    @Mock
    private MessClosureService messClosureService;

    private MonthlyBillService service;

    @BeforeEach
    void setUp() {

        service = new MonthlyBillService(
                userRepository,
                monthlyBillRepository,
                billVersionRepository,
                billItemRepository,
                membershipRepository,
                messFeeHistoryRepository,
                extraOrderRepository,
                paymentRepository,
                paymentAllocationRepository,
                balanceTransferRepository,
                entityManager,
                messClosureService
        );
    }

    private GenerateMonthlyBillRequest validRequest() {

        GenerateMonthlyBillRequest request =
                new GenerateMonthlyBillRequest();

        request.setCustomerId(10L);
        request.setBillingStartDate(LocalDate.of(2027, 1, 1));
        request.setBillingEndDate(LocalDate.of(2027, 1, 31));
        request.setDueDate(LocalDate.of(2027, 2, 5));
        request.setRemarks("Test bill");

        return request;
    }

    @Test
    void shouldRejectMissingRequiredFields() {

        GenerateMonthlyBillRequest request =
                new GenerateMonthlyBillRequest();

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.generateMonthlyBill(request)
        );

        assertEquals(
                "Customer, billing dates and due date are required.",
                exception.getMessage()
        );

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldRejectEndDateBeforeStartDate() {

        GenerateMonthlyBillRequest request = validRequest();

        request.setBillingStartDate(LocalDate.of(2027, 1, 31));
        request.setBillingEndDate(LocalDate.of(2027, 1, 1));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.generateMonthlyBill(request)
        );

        assertEquals(
                "Billing end date cannot be before start date.",
                exception.getMessage()
        );

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldRejectDueDateBeforeBillingEndDate() {

        GenerateMonthlyBillRequest request = validRequest();

        request.setDueDate(LocalDate.of(2027, 1, 30));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.generateMonthlyBill(request)
        );

        assertEquals(
                "Payment due date cannot be before the billing end date.",
                exception.getMessage()
        );

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldRejectCustomerThatDoesNotExist() {

        when(userRepository.findById(10L))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.generateMonthlyBill(validRequest())
        );

        assertEquals(
                "Customer not found.",
                exception.getMessage()
        );

        verify(userRepository).findById(10L);
        verifyNoInteractions(
                monthlyBillRepository,
                membershipRepository,
                messFeeHistoryRepository
        );
    }

    @Test
    void shouldRejectBillGenerationForNonCustomerAccount() {

        User owner = new User();

        owner.setUserId(10L);
        owner.setFullName("Test Owner");
        owner.setEmail("testowner@example.com");
        owner.setPasswordHash("test-password-hash");
        owner.setRole(User.Role.OWNER);

        when(userRepository.findById(10L))
                .thenReturn(Optional.of(owner));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.generateMonthlyBill(validRequest())
        );

        assertEquals(
                "Bills can only be generated for customers.",
                exception.getMessage()
        );

        verify(userRepository).findById(10L);
        verifyNoInteractions(
                monthlyBillRepository,
                membershipRepository,
                messFeeHistoryRepository
        );
    }

    @Test
    void shouldRejectInactiveCustomerAccount() {

        User customer = new User();

        customer.setUserId(10L);
        customer.setFullName("Inactive Customer");
        customer.setEmail("inactive@example.com");
        customer.setPasswordHash("test-password-hash");
        customer.setRole(User.Role.CUSTOMER);
        customer.setAccountStatus(User.AccountStatus.INACTIVE);

        when(userRepository.findById(10L))
                .thenReturn(Optional.of(customer));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.generateMonthlyBill(validRequest())
        );

        assertEquals(
                "This customer account is inactive.",
                exception.getMessage()
        );

        verify(userRepository).findById(10L);
        verifyNoInteractions(
                monthlyBillRepository,
                membershipRepository,
                messFeeHistoryRepository
        );
    }
}
