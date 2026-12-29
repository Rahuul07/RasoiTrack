
package com.rasoikatta.rasoitrack;

import com.rasoikatta.rasoitrack.dto.RecordPaymentRequest;
import com.rasoikatta.rasoitrack.entity.*;
import com.rasoikatta.rasoitrack.repository.*;
import com.rasoikatta.rasoitrack.service.PaymentAllocationService;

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
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentAllocationServiceTests {

    @Mock
    private PaymentAllocationRepository allocationRepository;

    @Mock
    private MonthlyBillRepository monthlyBillRepository;

    @Mock
    private BillVersionRepository billVersionRepository;

    @Mock
    private BillBalanceTransferRepository balanceTransferRepository;

    @InjectMocks
    private PaymentAllocationService service;

    private User customer;
    private Payment payment;

    private final Map<Long, BigDecimal> paidAmounts = new HashMap<>();
    private final Map<Long, MonthlyBill> bills = new HashMap<>();

    @BeforeEach
    void setUp() {

        customer = new User();
        customer.setUserId(10L);
        customer.setFullName("Test Customer");

        payment = new Payment();
        payment.setCustomer(customer);
        payment.setAmountPaid(new BigDecimal("150.00"));

        paidAmounts.clear();
        bills.clear();

        lenient()
                .when(monthlyBillRepository.findAllByCustomerIdForUpdate(anyLong()))
                .thenAnswer(invocation -> {
                    Long customerId = invocation.getArgument(0);

                    return bills.values().stream()
                            .filter(bill -> bill.getCustomer() != null
                                    && customerId.equals(
                                            bill.getCustomer().getUserId()))
                            .sorted(Comparator.comparing(MonthlyBill::getBillId))
                            .collect(java.util.stream.Collectors.toCollection(
                                    ArrayList::new));
                });

        lenient()
                .when(balanceTransferRepository.existsBySourceBill_BillId(anyLong()))
                .thenReturn(false);

        lenient()
                .when(allocationRepository.calculateTotalAllocatedForBill(anyLong()))
                .thenAnswer(invocation ->
                        paidAmounts.getOrDefault(
                                invocation.getArgument(0),
                                BigDecimal.ZERO
                        ));

        lenient()
                .when(billVersionRepository
                        .findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
                                anyLong(),
                                eq(BillVersion.VersionStatus.CONFIRMED)))
                .thenAnswer(invocation -> {
                    Long billId = invocation.getArgument(0);
                    MonthlyBill bill = bills.get(billId);

                    if (bill == null ||
                            bill.getBillStatus() != MonthlyBill.BillStatus.CONFIRMED) {
                        return Optional.empty();
                    }

                    BillVersion version = new BillVersion();
                    version.setGrandTotal(bill.getMonthlyFee());

                    return Optional.of(version);
                });
    }

    private MonthlyBill createBill(
            Long billId,
            LocalDate startDate,
            String total,
            MonthlyBill.BillStatus status) {

        MonthlyBill bill = new MonthlyBill();

        ReflectionTestUtils.setField(bill, "billId", billId);

        bill.setCustomer(customer);
        bill.setBillType(MonthlyBill.BillType.MONTHLY);
        bill.setBillingStartDate(startDate);
        bill.setMonthlyFee(new BigDecimal(total));
        bill.setBillStatus(status);

        bills.put(billId, bill);

        return bill;
    }

    private RecordPaymentRequest autoRequest() {

        RecordPaymentRequest request = new RecordPaymentRequest();
        request.setAllocationMode("AUTO");

        return request;
    }

    private RecordPaymentRequest manualRequest(
            Long billId,
            String amount) {

        RecordPaymentRequest.ManualAllocation allocation =
                new RecordPaymentRequest.ManualAllocation();

        allocation.setBillId(billId);
        allocation.setAmount(new BigDecimal(amount));

        RecordPaymentRequest request = new RecordPaymentRequest();
        request.setAllocationMode("MANUAL");
        request.setAllocations(List.of(allocation));

        return request;
    }

    private List<PaymentAllocation> savedAllocations() {

        ArgumentCaptor<PaymentAllocation> captor =
                ArgumentCaptor.forClass(PaymentAllocation.class);

        verify(allocationRepository, atLeastOnce()).save(captor.capture());

        return captor.getAllValues();
    }

    @Test
    void shouldLockCustomerBillsBeforeAutoAllocation() {

        createBill(
                1L, LocalDate.of(2026, 12, 19),
                "100.00", MonthlyBill.BillStatus.CONFIRMED);

        when(monthlyBillRepository.findAllByCustomerIdForUpdate(10L))
                .thenReturn(new ArrayList<>(bills.values()));

        payment.setAmountPaid(new BigDecimal("50.00"));

        service.allocatePayment(payment, autoRequest());

        verify(monthlyBillRepository).findAllByCustomerIdForUpdate(10L);
        assertEquals(1, savedAllocations().size());
    }

    @Test
    void autoAllocationShouldPayOldestBillFirst() {

        MonthlyBill newer = createBill(
                2L, LocalDate.of(2027, 1, 19),
                "100.00", MonthlyBill.BillStatus.CONFIRMED);

        MonthlyBill older = createBill(
                1L, LocalDate.of(2026, 12, 19),
                "100.00", MonthlyBill.BillStatus.CONFIRMED);

        when(monthlyBillRepository.findAllByCustomerIdForUpdate(10L))
                .thenReturn(new ArrayList<>(List.of(newer, older)));

        payment.setAmountPaid(new BigDecimal("150.00"));

        service.allocatePayment(payment, autoRequest());

        List<PaymentAllocation> allocations = savedAllocations();

        assertEquals(2, allocations.size());

        assertEquals(1L, allocations.get(0).getBill().getBillId());
        assertEquals(
                new BigDecimal("100.00"),
                allocations.get(0).getAllocatedAmount());

        assertEquals(2L, allocations.get(1).getBill().getBillId());
        assertEquals(
                new BigDecimal("50.00"),
                allocations.get(1).getAllocatedAmount());
    }

    @Test
    void autoAllocationShouldSkipFullyPaidAndDraftBills() {

        MonthlyBill paidBill = createBill(
                1L, LocalDate.of(2026, 12, 19),
                "100.00", MonthlyBill.BillStatus.CONFIRMED);

        MonthlyBill draftBill = createBill(
                2L, LocalDate.of(2027, 1, 19),
                "100.00", MonthlyBill.BillStatus.DRAFT);

        MonthlyBill unpaidBill = createBill(
                3L, LocalDate.of(2027, 2, 19),
                "100.00", MonthlyBill.BillStatus.CONFIRMED);

        paidAmounts.put(1L, new BigDecimal("100.00"));

        when(monthlyBillRepository.findAllByCustomerIdForUpdate(10L))
                .thenReturn(new ArrayList<>(
                        List.of(unpaidBill, draftBill, paidBill)));

        payment.setAmountPaid(new BigDecimal("30.00"));

        service.allocatePayment(payment, autoRequest());

        List<PaymentAllocation> allocations = savedAllocations();

        assertEquals(1, allocations.size());
        assertEquals(3L, allocations.get(0).getBill().getBillId());
        assertEquals(
                new BigDecimal("30.00"),
                allocations.get(0).getAllocatedAmount());
    }

    @Test
    void autoAllocationShouldRejectAmountAboveTotalUnpaidBalance() {

        MonthlyBill bill = createBill(
                1L, LocalDate.of(2026, 12, 19),
                "40.00", MonthlyBill.BillStatus.CONFIRMED);

        when(monthlyBillRepository.findAllByCustomerIdForUpdate(10L))
                .thenReturn(new ArrayList<>(List.of(bill)));

        payment.setAmountPaid(new BigDecimal("50.00"));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.allocatePayment(payment, autoRequest()));

        assertTrue(exception.getMessage().contains(
                "Payment exceeds the customer's total unpaid confirmed bills"));
    }

    @Test
    void manualAllocationShouldRejectDuplicateBillEntries() {

        MonthlyBill bill = createBill(
                1L, LocalDate.of(2026, 12, 19),
                "100.00", MonthlyBill.BillStatus.CONFIRMED);

        when(monthlyBillRepository.findAllByCustomerIdForUpdate(10L))
                .thenReturn(new ArrayList<>(List.of(bill)));

        RecordPaymentRequest.ManualAllocation first =
                new RecordPaymentRequest.ManualAllocation();

        first.setBillId(1L);
        first.setAmount(new BigDecimal("20.00"));

        RecordPaymentRequest.ManualAllocation second =
                new RecordPaymentRequest.ManualAllocation();

        second.setBillId(1L);
        second.setAmount(new BigDecimal("10.00"));

        RecordPaymentRequest request = new RecordPaymentRequest();
        request.setAllocationMode("MANUAL");
        request.setAllocations(List.of(first, second));

        payment.setAmountPaid(new BigDecimal("30.00"));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.allocatePayment(payment, request));

        assertTrue(exception.getMessage().contains(
                "A bill cannot appear more than once"));
    }

    @Test
    void manualAllocationShouldRejectAnotherCustomersBill() {

        User anotherCustomer = new User();
        anotherCustomer.setUserId(20L);

        MonthlyBill bill = createBill(
                1L, LocalDate.of(2026, 12, 19),
                "100.00", MonthlyBill.BillStatus.CONFIRMED);

        bill.setCustomer(anotherCustomer);

        when(monthlyBillRepository.findAllByCustomerIdForUpdate(10L))
                .thenReturn(new ArrayList<>());

        when(monthlyBillRepository.findById(1L))
                .thenReturn(Optional.of(bill));

        payment.setAmountPaid(new BigDecimal("20.00"));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.allocatePayment(
                        payment,
                        manualRequest(1L, "20.00")));

        assertTrue(exception.getMessage().contains(
                "another customer's bill"));

        verify(allocationRepository, never()).save(any());
    }

    @Test
    void manualAllocationShouldRequireExactPaymentAmount() {

        MonthlyBill bill = createBill(
                1L, LocalDate.of(2026, 12, 19),
                "100.00", MonthlyBill.BillStatus.CONFIRMED);

        when(monthlyBillRepository.findAllByCustomerIdForUpdate(10L))
                .thenReturn(new ArrayList<>(List.of(bill)));

        payment.setAmountPaid(new BigDecimal("20.00"));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.allocatePayment(
                        payment,
                        manualRequest(1L, "10.00")));

        assertTrue(exception.getMessage().contains(
                "Manual allocations must equal the total payment amount"));
    }

    @Test
    void manualAllocationShouldRejectAllocationAboveBillBalance() {

        MonthlyBill bill = createBill(
                1L, LocalDate.of(2026, 12, 19),
                "100.00", MonthlyBill.BillStatus.CONFIRMED);

        paidAmounts.put(1L, new BigDecimal("80.00"));

        when(monthlyBillRepository.findAllByCustomerIdForUpdate(10L))
                .thenReturn(new ArrayList<>(List.of(bill)));

        payment.setAmountPaid(new BigDecimal("30.00"));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.allocatePayment(
                        payment,
                        manualRequest(1L, "30.00")));

        assertTrue(exception.getMessage().contains(
                "Allocation exceeds the remaining amount"));
    }
}
