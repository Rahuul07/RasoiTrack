
package com.rasoikatta.rasoitrack.repository;

import com.rasoikatta.rasoitrack.entity.MealAttendance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MealAttendanceRepository
        extends JpaRepository<MealAttendance, Long> {

    Optional<MealAttendance>
    findByCustomer_UserIdAndAttendanceDateAndMealType(
            Long customerId,
            LocalDate attendanceDate,
            MealAttendance.MealType mealType
    );

    List<MealAttendance>
    findAllByCustomer_UserIdAndAttendanceDateOrderByMealType(
            Long customerId,
            LocalDate attendanceDate
    );

    List<MealAttendance>
    findAllByCustomer_UserIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
            Long customerId,
            LocalDate startDate,
            LocalDate endDate
    );

    List<MealAttendance>
    findAllByAttendanceDateOrderByCustomer_UserIdAscMealTypeAsc(
            LocalDate attendanceDate
    );

    List<MealAttendance>
    findAllByAttendanceDateBetweenOrderByAttendanceDateAscCustomer_UserIdAscMealTypeAsc(
            LocalDate startDate,
            LocalDate endDate
    );
}
