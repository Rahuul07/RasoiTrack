
package com.rasoikatta.rasoitrack.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public class RecordPaymentRequest {

    @NotNull(message = "Payment amount is required.")
    @DecimalMin(value = "0.01", message = "Payment amount must be greater than zero.")
    private BigDecimal amountPaid;

    @NotBlank(message = "Payment method is required.")
    private String paymentMethod;

    @Size(max = 255, message = "Transaction reference cannot exceed 255 characters.")
    private String transactionReference;

    private String allocationMode = "AUTO";

    @Valid
    private List<ManualAllocation> allocations;

    public BigDecimal getAmountPaid() {
        return amountPaid;
    }

    public void setAmountPaid(BigDecimal amountPaid) {
        this.amountPaid = amountPaid;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public void setTransactionReference(String transactionReference) {
        this.transactionReference = transactionReference;
    }

    public String getAllocationMode() {
        return allocationMode;
    }

    public void setAllocationMode(String allocationMode) {
        this.allocationMode = allocationMode;
    }

    public List<ManualAllocation> getAllocations() {
        return allocations;
    }

    public void setAllocations(List<ManualAllocation> allocations) {
        this.allocations = allocations;
    }

    public static class ManualAllocation {

        @NotNull
        private Long billId;

        @NotNull
        @DecimalMin("0.01")
        private BigDecimal amount;

        public Long getBillId() {
            return billId;
        }

        public void setBillId(Long billId) {
            this.billId = billId;
        }

        public BigDecimal getAmount() {
            return amount;
        }

        public void setAmount(BigDecimal amount) {
            this.amount = amount;
        }
    }
}
