
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.AttendanceChangeHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AttendanceChangeHistoryRepository
        extends JpaRepository<AttendanceChangeHistory, Long> {

    List<AttendanceChangeHistory>
    findAllByAttendance_AttendanceIdOrderByChangedAtDesc(Long attendanceId);
}
