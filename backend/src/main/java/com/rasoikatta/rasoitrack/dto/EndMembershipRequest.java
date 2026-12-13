
package com.rasoikatta.rasoitrack.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class EndMembershipRequest {

    @NotNull(message = "Effective last date is required.")
    private LocalDate effectiveLastDate;

    @Size(max = 255, message = "Reason cannot exceed 255 characters.")
    private String reason;

    @Size(max = 255, message = "Remarks cannot exceed 255 characters.")
    private String remarks;

    public LocalDate getEffectiveLastDate() {
        return effectiveLastDate;
    }

    public void setEffectiveLastDate(LocalDate effectiveLastDate) {
        this.effectiveLastDate = effectiveLastDate;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }
}
