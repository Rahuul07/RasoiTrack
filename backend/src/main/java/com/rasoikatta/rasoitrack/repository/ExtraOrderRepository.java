package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.ExtraOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface ExtraOrderRepository
        extends JpaRepository<ExtraOrder, Long> {

    List<ExtraOrder>
    findAllByCustomer_UserIdAndOrderDateGreaterThanEqualAndOrderDateLessThanOrderByOrderDateAsc(
            Long customerId,
            LocalDateTime startDate,
            LocalDateTime endDate
    );

    List<ExtraOrder> findAllByOrderByOrderDateDesc();

    List<ExtraOrder>
    findAllByCustomer_UserIdOrderByOrderDateDesc(Long customerId);

    List<ExtraOrder>
    findAllByExtraItem_ItemIdOrderByOrderDateDesc(Long itemId);
}