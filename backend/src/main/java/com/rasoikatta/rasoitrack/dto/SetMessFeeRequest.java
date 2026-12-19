
package com.rasoikatta.rasoitrack.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class SetMessFeeRequest {

    private BigDecimal monthlyFee;
    private LocalDate effectiveFrom;
    private String remarks;

    public BigDecimal getMonthlyFee() {
        return monthlyFee;
    }

    public void setMonthlyFee(BigDecimal monthlyFee) {
        this.monthlyFee = monthlyFee;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public void setEffectiveFrom(LocalDate effectiveFrom) {
        this.effectiveFrom = effectiveFrom;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }
}
