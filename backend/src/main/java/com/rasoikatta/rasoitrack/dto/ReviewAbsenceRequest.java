
package com.rasoikatta.rasoitrack.dto;

import jakarta.validation.constraints.NotNull;

public class ReviewAbsenceRequest {

    @NotNull(message = "Review decision is required")
    private Decision decision;

    public enum Decision {
        APPROVED,
        REJECTED
    }

    public Decision getDecision() {
        return decision;
    }

    public void setDecision(Decision decision) {
        this.decision = decision;
    }
}
