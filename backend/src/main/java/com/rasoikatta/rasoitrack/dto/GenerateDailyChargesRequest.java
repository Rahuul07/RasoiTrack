
package com.rasoikatta.rasoitrack.dto;

import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

public class GenerateDailyChargesRequest {

    @PastOrPresent(message = "Calculation date cannot be in the future.")
    private LocalDate asOfDate;

    public LocalDate getAsOfDate() {
        return asOfDate;
    }

    public void setAsOfDate(LocalDate asOfDate) {
        this.asOfDate = asOfDate;
    }
}
