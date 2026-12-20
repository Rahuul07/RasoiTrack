
package com.rasoikatta.rasoitrack.dto;

import com.rasoikatta.rasoitrack.entity.Refund;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class RecordRefundRequest {

    @NotNull(message = "Refund amount is required.")
    @DecimalMin(value = "0.01", message = "Refund amount must be greater than zero.")
    private BigDecimal refundAmount;

    @NotNull(message = "Refund method is required.")
    private Refund.RefundMethod refundMethod;

    @NotBlank(message = "Refund reason is required.")
    @Size(max = 255, message = "Reason cannot exceed 255 characters.")
    private String reason;

    public BigDecimal getRefundAmount() {
        return refundAmount;
    }

    public void setRefundAmount(BigDecimal refundAmount) {
        this.refundAmount = refundAmount;
    }

    public Refund.RefundMethod getRefundMethod() {
        return refundMethod;
    }

    public void setRefundMethod(Refund.RefundMethod refundMethod) {
        this.refundMethod = refundMethod;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
