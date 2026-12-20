
package com.rasoikatta.rasoitrack.dto;

import com.rasoikatta.rasoitrack.entity.Refund;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class RefundResponse {

    private Long refundId;
    private Long customerId;
    private Long billId;
    private BigDecimal refundAmount;
    private Refund.RefundMethod refundMethod;
    private LocalDateTime refundDate;
    private Refund.RefundStatus refundStatus;
    private String reason;
    private Long processedBy;
    private LocalDateTime createdAt;

    public Long getRefundId() {
        return refundId;
    }

    public void setRefundId(Long refundId) {
        this.refundId = refundId;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public Long getBillId() {
        return billId;
    }

    public void setBillId(Long billId) {
        this.billId = billId;
    }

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

    public LocalDateTime getRefundDate() {
        return refundDate;
    }

    public void setRefundDate(LocalDateTime refundDate) {
        this.refundDate = refundDate;
    }

    public Refund.RefundStatus getRefundStatus() {
        return refundStatus;
    }

    public void setRefundStatus(Refund.RefundStatus refundStatus) {
        this.refundStatus = refundStatus;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Long getProcessedBy() {
        return processedBy;
    }

    public void setProcessedBy(Long processedBy) {
        this.processedBy = processedBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
