
package com.rasoikatta.rasoitrack;

import com.rasoikatta.rasoitrack.entity.MessClosure;
import com.rasoikatta.rasoitrack.entity.MessClosureDeduction;
import com.rasoikatta.rasoitrack.entity.User;
import com.rasoikatta.rasoitrack.repository.*;
import com.rasoikatta.rasoitrack.service.BrevoEmailService;
import com.rasoikatta.rasoitrack.service.MessClosureService;
import com.rasoikatta.rasoitrack.service.NotificationService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MessClosureProcessingTests {

    @Mock private MessClosureRepository closureRepository;
    @Mock private MessClosureDeductionRepository deductionRepository;
    @Mock private UserRepository userRepository;
    @Mock private CustomerMembershipRepository membershipRepository;
    @Mock private MonthlyBillRepository monthlyBillRepository;
    @Mock private BillVersionRepository billVersionRepository;
    @Mock private BillItemRepository billItemRepository;
    @Mock private NotificationService notificationService;
    @Mock private BrevoEmailService brevoEmailService;

    @InjectMocks
    private MessClosureService service;

    private User owner() {
        User owner = new User();
        owner.setUserId(10L);
        owner.setEmail("owner@test.com");
        owner.setRole(User.Role.OWNER);
        owner.setAccountStatus(User.AccountStatus.ACTIVE);
        return owner;
    }

    @Test
    void processPendingShouldRejectMissingOwner() {
        when(userRepository.findByEmail("missing@test.com"))
                .thenReturn(Optional.empty());

        assertEquals("Owner account not found.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.processPending("missing@test.com"))
                        .getMessage());
    }

    @Test
    void processPendingShouldReturnZeroCountsWhenNoRowsExist() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));
        when(deductionRepository
                .findAllByDeductionStatusOrderByClosureDateAsc(
                        MessClosureDeduction.DeductionStatus.PENDING))
                .thenReturn(List.of());

        Map<String, Object> result =
                service.processPending("owner@test.com");

        assertEquals(0, result.get("processedRows"));
        assertEquals(0, result.get("newlyAppliedRows"));
        assertEquals(0, result.get("stillPendingRows"));
        assertEquals(0, result.get("notEligibleRows"));
    }

    @Test
    void getClosuresShouldRejectMissingOwner() {
        when(userRepository.findByEmail("missing@test.com"))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.getClosures("missing@test.com"));
    }

    @Test
    void getClosuresShouldReturnEmptyListWhenNoClosuresExist() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));
        when(closureRepository.findAllByOrderByStartDateDesc())
                .thenReturn(List.of());

        assertTrue(service.getClosures("owner@test.com").isEmpty());
    }

    @Test
    void cancelClosureShouldRejectMissingOwner() {
        when(userRepository.findByEmail("missing@test.com"))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.cancelClosure(1L, "missing@test.com"));
    }

    @Test
    void cancelClosureShouldRejectUnknownClosure() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));
        when(closureRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertEquals("Mess closure not found.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.cancelClosure(1L, "owner@test.com"))
                        .getMessage());
    }

    @Test
    void cancelClosureShouldRejectAlreadyCancelledClosure() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        MessClosure closure = new MessClosure();
        closure.setClosureStatus(MessClosure.ClosureStatus.CANCELLED);

        when(closureRepository.findById(1L))
                .thenReturn(Optional.of(closure));

        assertEquals(
                "This mess closure has already been cancelled.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.cancelClosure(1L, "owner@test.com"))
                        .getMessage());
    }

    @Test
    void cancelClosureShouldCancelClosureWhenNoDeductionRowsExist() {
        when(userRepository.findByEmail("owner@test.com"))
                .thenReturn(Optional.of(owner()));

        MessClosure closure = new MessClosure();
        closure.setClosureStatus(MessClosure.ClosureStatus.ACTIVE);

        when(closureRepository.findById(1L))
                .thenReturn(Optional.of(closure));
        when(deductionRepository.findAllByMessClosure_MessClosureId(1L))
                .thenReturn(List.of());

        Map<String, Object> result =
                service.cancelClosure(1L, "owner@test.com");

        assertEquals("CANCELLED", result.get("status"));
        assertEquals(0, result.get("affectedCustomerDays"));
        assertEquals(MessClosure.ClosureStatus.CANCELLED,
                closure.getClosureStatus());

        verify(closureRepository).save(closure);
    }
}
