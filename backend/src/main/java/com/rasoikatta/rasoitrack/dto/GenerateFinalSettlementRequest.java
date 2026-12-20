package com.rasoikatta.rasoitrack.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class GenerateFinalSettlementRequest {

    @NotNull(message = "Membership ID is required.")
    private Long membershipId;

    @Size(max = 255, message = "Remarks cannot exceed 255 characters.")
    private String remarks;

    public Long getMembershipId() {
        return membershipId;
    }

    public void setMembershipId(Long membershipId) {
        this.membershipId = membershipId;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }
}