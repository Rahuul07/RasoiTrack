
package com.rasoikatta.rasoitrack;

import com.rasoikatta.rasoitrack.entity.BillVersion;
import com.rasoikatta.rasoitrack.entity.MonthlyBill;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.BillBalanceTransferRepository;
import com.rasoikatta.rasoitrack.repository.BillItemRepository;
import com.rasoikatta.rasoitrack.repository.BillVersionRepository;
import com.rasoikatta.rasoitrack.repository.MonthlyBillRepository;
import com.rasoikatta.rasoitrack.repository.PaymentAllocationRepository;
import com.rasoikatta.rasoitrack.repository.PaymentRepository;
import com.rasoikatta.rasoitrack.repository.UserRepository;
import com.rasoikatta.rasoitrack.service.BillConfirmationService;
import com.rasoikatta.rasoitrack.service.NotificationService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BillConfirmationServiceTests {

    @Mock
    private MonthlyBillRepository monthlyBillRepository;

    @Mock
    private BillVersionRepository billVersionRepository;

    @Mock
    private BillItemRepository billItemRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentAllocationRepository paymentAllocationRepository;

    @Mock
    private BillBalanceTransferRepository balanceTransferRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private BillConfirmationService service;

    @BeforeEach
    void setUp() {
        service = new BillConfirmationService(
                monthlyBillRepository,
                billVersionRepository,
                billItemRepository,
                userRepository,
                paymentRepository,
                paymentAllocationRepository,
                balanceTransferRepository,
                notificationService,
                eventPublisher
        );
    }

    private User createOwner(
            User.Role role,
            User.AccountStatus status
    ) {
        User owner = new User();
        owner.setUserId(10L);
        owner.setFullName("Test Owner");
        owner.setEmail("owner@example.com");
        owner.setRole(role);
        owner.setAccountStatus(status);
        return owner;
    }

    @Test
    void shouldRejectWhenOwnerAccountDoesNotExist() {
        when(userRepository.findByEmail("missing@example.com"))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.confirmBill(1L, "missing@example.com")
        );

        assertEquals("Owner account not found.", exception.getMessage());

        verifyNoInteractions(monthlyBillRepository);
    }

    @Test
    void shouldRejectWhenUserIsNotOwner() {
        User customer = createOwner(
                User.Role.CUSTOMER,
                User.AccountStatus.ACTIVE
        );

        when(userRepository.findByEmail("owner@example.com"))
                .thenReturn(Optional.of(customer));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.confirmBill(1L, "owner@example.com")
        );

        assertEquals(
                "Only an active Owner can confirm bills.",
                exception.getMessage()
        );

        verifyNoInteractions(monthlyBillRepository);
    }

    @Test
    void shouldRejectWhenOwnerAccountIsInactive() {
        User owner = createOwner(
                User.Role.OWNER,
                User.AccountStatus.INACTIVE
        );

        when(userRepository.findByEmail("owner@example.com"))
                .thenReturn(Optional.of(owner));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.confirmBill(1L, "owner@example.com")
        );

        assertEquals(
                "Only an active Owner can confirm bills.",
                exception.getMessage()
        );

        verifyNoInteractions(monthlyBillRepository);
    }

    @Test
    void shouldRejectWhenBillDoesNotExist() {
        User owner = createOwner(
                User.Role.OWNER,
                User.AccountStatus.ACTIVE
        );

        when(userRepository.findByEmail("owner@example.com"))
                .thenReturn(Optional.of(owner));

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.confirmBill(1L, "owner@example.com")
        );

        assertEquals("Bill not found.", exception.getMessage());
    }

    @Test
    void shouldRejectWhenBillIsVoid() {
        User owner = createOwner(
                User.Role.OWNER,
                User.AccountStatus.ACTIVE
        );

        MonthlyBill bill = new MonthlyBill();
        bill.setBillStatus(MonthlyBill.BillStatus.VOID);

        when(userRepository.findByEmail("owner@example.com"))
                .thenReturn(Optional.of(owner));

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(bill));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.confirmBill(1L, "owner@example.com")
        );

        assertEquals(
                "A void bill cannot be confirmed.",
                exception.getMessage()
        );

        verifyNoInteractions(billVersionRepository);
    }

    @Test
    void shouldRejectWhenNoDraftVersionExists() {
        User owner = createOwner(
                User.Role.OWNER,
                User.AccountStatus.ACTIVE
        );

        MonthlyBill bill = new MonthlyBill();
        bill.setBillStatus(MonthlyBill.BillStatus.DRAFT);

        when(userRepository.findByEmail("owner@example.com"))
                .thenReturn(Optional.of(owner));

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(bill));

        when(billVersionRepository
                .findFirstByMonthlyBill_BillIdAndVersionStatus(
                        1L,
                        BillVersion.VersionStatus.DRAFT
                ))
                .thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.confirmBill(1L, "owner@example.com")
        );

        assertEquals(
                "No DRAFT bill version is available for confirmation.",
                exception.getMessage()
        );
    }
}
