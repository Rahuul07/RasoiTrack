    package com.rasoikatta.rasoitrack.entity;

    import jakarta.persistence.*;
    import java.math.BigDecimal;
    import java.time.LocalDate;
    import java.time.LocalDateTime;

    @Entity
    @Table(name = "extra_item_prices")
    public class ExtraItemPrice {

        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        @Column(name = "price_id")
        private Long priceId;

        @ManyToOne(fetch = FetchType.LAZY)
        @JoinColumn(name = "item_id", nullable = false)
        private ExtraItem item;

        @Column(name = "price", nullable = false, precision = 10, scale = 2)
        private BigDecimal price;

        @Column(name = "effective_from", nullable = false)
        private LocalDate effectiveFrom;

        @Column(name = "effective_until")
        private LocalDate effectiveUntil;

        @ManyToOne(fetch = FetchType.LAZY)
        @JoinColumn(name = "created_by")
        private User createdBy;

        @Column(name = "created_at", insertable = false, updatable = false)
        private LocalDateTime createdAt;

        public Long getPriceId() {
            return priceId;
        }

        public void setPriceId(Long priceId) {
            this.priceId = priceId;
        }

        public ExtraItem getItem() {
            return item;
        }

        public void setItem(ExtraItem item) {
            this.item = item;
        }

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

        public LocalDate getEffectiveUntil() {
            return effectiveUntil;
        }

        public void setEffectiveUntil(LocalDate effectiveUntil) {
            this.effectiveUntil = effectiveUntil;
        }

        public User getCreatedBy() {
            return createdBy;
        }

        public void setCreatedBy(User createdBy) {
            this.createdBy = createdBy;
        }

        public LocalDateTime getCreatedAt() {
            return createdAt;
        }
    }