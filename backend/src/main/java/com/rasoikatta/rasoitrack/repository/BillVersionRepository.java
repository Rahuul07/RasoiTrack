package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.BillVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface BillVersionRepository extends JpaRepository<BillVersion, Long> {

    // Existing method: lock a version while updating it.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<BillVersion>
    findFirstByMonthlyBill_BillIdAndVersionStatus(
            Long billId,
            BillVersion.VersionStatus versionStatus
    );

    // Existing method: get all versions, newest first.
    List<BillVersion> findAllByMonthlyBill_BillIdOrderByVersionNumberDesc(
            Long billId
    );

    // Check whether a bill already has a version with this status.
    boolean existsByMonthlyBill_BillIdAndVersionStatus(
            Long billId,
            BillVersion.VersionStatus versionStatus
    );

    // Get the latest version number for a bill.
    Optional<BillVersion>
    findFirstByMonthlyBill_BillIdOrderByVersionNumberDesc(Long billId);
}