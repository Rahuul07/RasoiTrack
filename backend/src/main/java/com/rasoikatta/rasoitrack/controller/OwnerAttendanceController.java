
package com.rasoikatta.rasoitrack.controller;

import com.rasoikatta.rasoitrack.dto.AttendanceResponse;
import com.rasoikatta.rasoitrack.dto.CorrectAttendanceRequest;
import com.rasoikatta.rasoitrack.dto.MarkAttendanceRequest;
import com.rasoikatta.rasoitrack.entity.AttendanceChangeHistory;
import com.rasoikatta.rasoitrack.entity.MealAttendance;
import com.rasoikatta.rasoitrack.service.OwnerAttendanceService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/owner/attendance")
@CrossOrigin(origins = "http://localhost:5173")
public class OwnerAttendanceController {

    private final OwnerAttendanceService attendanceService;

    public OwnerAttendanceController(
            OwnerAttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    // Mark attendance
    @PostMapping
    public ResponseEntity<?> markAttendance(
            @Valid @RequestBody MarkAttendanceRequest request,
            Authentication authentication) {

        try {
            MealAttendance attendance =
                    attendanceService.markAttendance(
                            request, authentication.getName());

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(new AttendanceResponse(attendance));

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    // Correct existing attendance
    @PatchMapping("/{attendanceId}")
    public ResponseEntity<?> correctAttendance(
            @PathVariable Long attendanceId,
            @Valid @RequestBody CorrectAttendanceRequest request,
            Authentication authentication) {

        try {
            MealAttendance attendance =
                    attendanceService.correctAttendance(
                            attendanceId,
                            request.getNewStatus(),
                            request.getReason(),
                            authentication.getName());

            return ResponseEntity.ok(new AttendanceResponse(attendance));

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    // View all customer attendance for a particular date
    @GetMapping("/date")
    public ResponseEntity<?> getAttendanceForDate(
            @RequestParam LocalDate date,
            Authentication authentication) {

        try {
            List<AttendanceResponse> response =
                    attendanceService.getAttendanceForDate(
                                    date, authentication.getName())
                            .stream()
                            .map(AttendanceResponse::new)
                            .toList();

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    // View one customer's attendance for a date range
    @GetMapping("/customers/{customerId}")
    public ResponseEntity<?> getCustomerAttendance(
            @PathVariable Long customerId,
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate) {

        try {
            List<AttendanceResponse> response =
                    attendanceService.getCustomerAttendance(
                                    customerId, startDate, endDate)
                            .stream()
                            .map(AttendanceResponse::new)
                            .toList();

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }

    // View correction history for an attendance record
    @GetMapping("/{attendanceId}/history")
    public ResponseEntity<?> getAttendanceHistory(
            @PathVariable Long attendanceId,
            Authentication authentication) {

        try {
            List<AttendanceChangeHistory> history =
                    attendanceService.getAttendanceHistory(
                            attendanceId, authentication.getName());

            List<Map<String, Object>> response = history.stream()
                    .map(record -> {
                        Map<String, Object> item = new LinkedHashMap<>();

                        item.put("historyId", record.getHistoryId());
                        item.put("attendanceId",
                                record.getAttendance().getAttendanceId());
                        item.put("oldStatus", record.getOldStatus());
                        item.put("newStatus", record.getNewStatus());
                        item.put("changedBy",
                                record.getChangedBy() != null
                                        ? record.getChangedBy().getUserId()
                                        : null);
                        item.put("changeReason", record.getChangeReason());
                        item.put("changedAt", record.getChangedAt());

                        return item;
                    })
                    .toList();

            return ResponseEntity.ok(response);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", exception.getMessage()));
        }
    }
}
