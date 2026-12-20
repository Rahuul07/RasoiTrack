package com.rasoikatta.rasoitrack.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class ExtraItemPriceRequest {

    private BigDecimal price;
    private LocalDate effectiveFrom;

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public void setEffectiveFrom(LocalDate effectiveFrom) {
        this.effectiveFrom = effectiveFrom;
    }
}   