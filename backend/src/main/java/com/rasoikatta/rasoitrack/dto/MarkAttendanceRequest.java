
package com.rasoikatta.rasoitrack.dto;

import com.rasoikatta.rasoitrack.entity.MealAttendance;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class MarkAttendanceRequest {

    @NotNull(message = "Customer ID is required")
    private Long customerId;

    @NotNull(message = "Attendance date is required")
    private LocalDate attendanceDate;

    @NotNull(message = "Meal type is required")
    private MealAttendance.MealType mealType;

    @NotNull(message = "Attendance status is required")
    private MealAttendance.AttendanceStatus attendanceStatus;

    @Size(max = 255, message = "Remarks cannot exceed 255 characters")
    private String remarks;

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public LocalDate getAttendanceDate() {
        return attendanceDate;
    }

    public void setAttendanceDate(LocalDate attendanceDate) {
        this.attendanceDate = attendanceDate;
    }

    public MealAttendance.MealType getMealType() {
        return mealType;
    }

    public void setMealType(MealAttendance.MealType mealType) {
        this.mealType = mealType;
    }

    public MealAttendance.AttendanceStatus getAttendanceStatus() {
        return attendanceStatus;
    }

    public void setAttendanceStatus(
            MealAttendance.AttendanceStatus attendanceStatus) {
        this.attendanceStatus = attendanceStatus;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }
}
