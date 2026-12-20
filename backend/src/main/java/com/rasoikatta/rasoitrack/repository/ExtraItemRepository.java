package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.ExtraItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExtraItemRepository extends JpaRepository<ExtraItem, Long> {

    List<ExtraItem> findAllByOrderByItemNameAsc();

    List<ExtraItem> findAllByAvailableOrderByItemNameAsc(Boolean available);

    Optional<ExtraItem> findByItemNameIgnoreCase(String itemName);

    boolean existsByItemNameIgnoreCase(String itemName);
}