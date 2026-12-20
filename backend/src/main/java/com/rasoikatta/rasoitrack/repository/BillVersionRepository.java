
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.BillVersion;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface BillVersionRepository
        extends JpaRepository<BillVersion, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<BillVersion>
    findFirstByMonthlyBill_BillIdAndVersionStatus(
            Long billId,
            BillVersion.VersionStatus versionStatus);

    List<BillVersion>
    findAllByMonthlyBill_BillIdOrderByVersionNumberDesc(Long billId);

    boolean existsByMonthlyBill_BillIdAndVersionStatus(
            Long billId,
            BillVersion.VersionStatus versionStatus);

    Optional<BillVersion>
    findFirstByMonthlyBill_BillIdOrderByVersionNumberDesc(Long billId);

    Optional<BillVersion>
    findFirstByMonthlyBill_BillIdAndVersionStatusOrderByVersionNumberDesc(
            Long billId,
            BillVersion.VersionStatus versionStatus);
}
