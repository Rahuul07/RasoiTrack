package com.rasoikatta.rasoitrack.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class FinalSettlementResponse {

    private Long billId;
    private Long customerId;
    private Long membershipId;
    private LocalDate billingStartDate;
    private LocalDate leavingDate;

    private BigDecimal mealCharges;
    private BigDecimal extraItemCharges;
    private BigDecimal dailyMessCharges;
    private BigDecimal previousBalance;
    private BigDecimal totalBeforeDeductions;
    private BigDecimal totalPaymentsReceived;
    private BigDecimal amountLeftToPay;

    private String billStatus;
    private String paymentStatus;
    private List<String> notes;

    public Long getBillId() {
        return billId;
    }

    public void setBillId(Long billId) {
        this.billId = billId;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public Long getMembershipId() {
        return membershipId;
    }

    public void setMembershipId(Long membershipId) {
        this.membershipId = membershipId;
    }

    public LocalDate getBillingStartDate() {
        return billingStartDate;
    }

    public void setBillingStartDate(LocalDate billingStartDate) {
        this.billingStartDate = billingStartDate;
    }

    public LocalDate getLeavingDate() {
        return leavingDate;
    }

    public void setLeavingDate(LocalDate leavingDate) {
        this.leavingDate = leavingDate;
    }

    public BigDecimal getMealCharges() {
        return mealCharges;
    }

    public void setMealCharges(BigDecimal mealCharges) {
        this.mealCharges = mealCharges;
    }

    public BigDecimal getExtraItemCharges() {
        return extraItemCharges;
    }

    public void setExtraItemCharges(BigDecimal extraItemCharges) {
        this.extraItemCharges = extraItemCharges;
    }

    public BigDecimal getDailyMessCharges() {
        return dailyMessCharges;
    }

    public void setDailyMessCharges(BigDecimal dailyMessCharges) {
        this.dailyMessCharges = dailyMessCharges;
    }

    public BigDecimal getPreviousBalance() {
        return previousBalance;
    }

    public void setPreviousBalance(BigDecimal previousBalance) {
        this.previousBalance = previousBalance;
    }

    public BigDecimal getTotalBeforeDeductions() {
        return totalBeforeDeductions;
    }

    public void setTotalBeforeDeductions(BigDecimal totalBeforeDeductions) {
        this.totalBeforeDeductions = totalBeforeDeductions;
    }

    public BigDecimal getTotalPaymentsReceived() {
        return totalPaymentsReceived;
    }

    public void setTotalPaymentsReceived(BigDecimal totalPaymentsReceived) {
        this.totalPaymentsReceived = totalPaymentsReceived;
    }

    public BigDecimal getAmountLeftToPay() {
        return amountLeftToPay;
    }

    public void setAmountLeftToPay(BigDecimal amountLeftToPay) {
        this.amountLeftToPay = amountLeftToPay;
    }

    public String getBillStatus() {
        return billStatus;
    }

    public void setBillStatus(String billStatus) {
        this.billStatus = billStatus;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public List<String> getNotes() {
        return notes;
    }

    public void setNotes(List<String> notes) {
        this.notes = notes;
    }
}