package com.rasoikatta.rasoitrack.dto;

import com.rasoikatta.rasoitrack.entity.MealAttendance;

import java.time.LocalDate;

public record CustomerAttendanceResponse(
        Long attendanceId,
        LocalDate attendanceDate,
        String mealType,
        String attendanceStatus,
        String remarks
) {
    public static CustomerAttendanceResponse from(MealAttendance attendance) {
        return new CustomerAttendanceResponse(
                attendance.getAttendanceId(),
                attendance.getAttendanceDate(),
                attendance.getMealType().name(),
                attendance.getAttendanceStatus().name(),
                attendance.getRemarks()
        );
    }
}