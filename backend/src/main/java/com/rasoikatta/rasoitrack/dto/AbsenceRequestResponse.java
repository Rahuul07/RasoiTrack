
package com.rasoikatta.rasoitrack.dto;

import com.rasoikatta.rasoitrack.entity.CustomerAbsenceRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class AbsenceRequestResponse {

    private Long requestId;
    private Long customerId;
    private String customerName;
    private LocalDate startDate;
    private LocalDate endDate;
    private String requestStatus;
    private String deductionStatus;
    private BigDecimal deductionAmount;
    private String deductionReason;
    private LocalDateTime createdAt;

    public AbsenceRequestResponse(CustomerAbsenceRequest request) {
        this.requestId = request.getRequestId();
        this.customerId = request.getCustomer().getUserId();
        this.customerName = request.getCustomer().getFullName();
        this.startDate = request.getStartDate();
        this.endDate = request.getEndDate();
        this.requestStatus = request.getRequestStatus().name();
        this.deductionStatus = request.getDeductionStatus().name();
        this.deductionAmount = request.getDeductionAmount();
        this.deductionReason = request.getDeductionReason();
        this.createdAt = request.getCreatedAt();
    }

    public Long getRequestId() {
        return requestId;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public String getRequestStatus() {
        return requestStatus;
    }

    public String getDeductionStatus() {
        return deductionStatus;
    }

    public BigDecimal getDeductionAmount() {
        return deductionAmount;
    }

    public String getDeductionReason() {
        return deductionReason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
