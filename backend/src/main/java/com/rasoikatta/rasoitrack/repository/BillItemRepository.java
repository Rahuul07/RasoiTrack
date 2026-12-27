package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.BillItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface BillItemRepository extends JpaRepository<BillItem, Long> {

    // Existing methods: find or check an item by its source.
    Optional<BillItem> findBySourceTypeAndSourceId(
            String sourceType,
            Long sourceId
    );

    boolean existsBySourceTypeAndSourceId(
            String sourceType,
            Long sourceId
    );

    // Existing method: get items of a particular type.
    List<BillItem> findAllByBillVersion_VersionIdAndItemType(
            Long versionId,
            BillItem.ItemType itemType
    );

    // Existing method: calculate deductions of a particular type.
    @Query("""
        SELECT COALESCE(SUM(ABS(item.totalAmount)), 0)
        FROM BillItem item
        WHERE item.billVersion.versionId = :versionId
        AND item.itemType = :itemType
        """)
    BigDecimal calculateTotalDeductions(
            @Param("versionId") Long versionId,
            @Param("itemType") BillItem.ItemType itemType
    );

    // Combined absence and full-day mess-closure deductions share one monthly-fee cap.
    @Query("""
        SELECT COALESCE(SUM(ABS(item.totalAmount)), 0)
        FROM BillItem item
        WHERE item.billVersion.versionId = :versionId
        AND (item.itemType = :absenceType OR item.itemType = :closureType)
        """)
    BigDecimal calculateTotalSharedAbsenceAndClosureDeductions(
            @Param("versionId") Long versionId,
            @Param("absenceType") BillItem.ItemType absenceType,
            @Param("closureType") BillItem.ItemType closureType
    );

    // Get every item belonging to a bill version.
    List<BillItem> findAllByBillVersion_VersionIdOrderByBillItemIdAsc(
            Long versionId
    );

    // Calculate the complete item total for a bill version.
    @Query("""
        SELECT COALESCE(SUM(item.totalAmount), 0)
        FROM BillItem item
        WHERE item.billVersion.versionId = :versionId
        """)
    BigDecimal calculateVersionItemTotal(
            @Param("versionId") Long versionId
    );
}