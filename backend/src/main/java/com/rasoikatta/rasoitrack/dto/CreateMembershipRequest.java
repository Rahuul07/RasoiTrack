
package com.rasoikatta.rasoitrack.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class CreateMembershipRequest {

    @NotNull(message = "Joining date is required.")
    private LocalDate joiningDate;

    @Size(max = 255, message = "Remarks cannot exceed 255 characters.")
    private String remarks;

    public LocalDate getJoiningDate() {
        return joiningDate;
    }

    public void setJoiningDate(LocalDate joiningDate) {
        this.joiningDate = joiningDate;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }
}
