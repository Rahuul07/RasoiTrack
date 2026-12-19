
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.BillItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface BillItemRepository extends JpaRepository<BillItem, Long> {

    Optional<BillItem> findBySourceTypeAndSourceId(
            String sourceType,
            Long sourceId
    );

    boolean existsBySourceTypeAndSourceId(
            String sourceType,
            Long sourceId
    );

    List<BillItem> findAllByBillVersion_VersionIdAndItemType(
            Long versionId,
            BillItem.ItemType itemType
    );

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
}
