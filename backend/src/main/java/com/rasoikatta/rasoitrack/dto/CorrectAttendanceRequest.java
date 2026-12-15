
package com.rasoikatta.rasoitrack.dto;

import com.rasoikatta.rasoitrack.entity.MealAttendance;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class CorrectAttendanceRequest {

    @NotNull(message = "New attendance status is required")
    private MealAttendance.AttendanceStatus newStatus;

    @NotBlank(message = "Correction reason is required")
    @Size(max = 255, message = "Reason cannot exceed 255 characters")
    private String reason;

    public MealAttendance.AttendanceStatus getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(MealAttendance.AttendanceStatus newStatus) {
        this.newStatus = newStatus;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
