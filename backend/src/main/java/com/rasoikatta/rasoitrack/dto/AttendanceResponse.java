
package com.rasoikatta.rasoitrack.dto;

import com.rasoikatta.rasoitrack.entity.MealAttendance;

import java.time.LocalDate;

public class AttendanceResponse {

    private Long attendanceId;
    private Long customerId;
    private String customerName;
    private LocalDate attendanceDate;
    private String mealType;
    private String attendanceStatus;
    private Long markedBy;
    private String remarks;

    public AttendanceResponse(MealAttendance attendance) {
        this.attendanceId = attendance.getAttendanceId();
        this.customerId = attendance.getCustomer().getUserId();
        this.customerName = attendance.getCustomer().getFullName();
        this.attendanceDate = attendance.getAttendanceDate();
        this.mealType = attendance.getMealType().name();
        this.attendanceStatus = attendance.getAttendanceStatus().name();

        this.markedBy = attendance.getMarkedBy() != null
                ? attendance.getMarkedBy().getUserId()
                : null;

        this.remarks = attendance.getRemarks();
    }

    public Long getAttendanceId() {
        return attendanceId;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public LocalDate getAttendanceDate() {
        return attendanceDate;
    }

    public String getMealType() {
        return mealType;
    }

    public String getAttendanceStatus() {
        return attendanceStatus;
    }

    public Long getMarkedBy() {
        return markedBy;
    }

    public String getRemarks() {
        return remarks;
    }
}
