
package com.rasoikatta.rasoitrack.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "attendance_change_history")
public class AttendanceChangeHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "history_id")
    private Long historyId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attendance_id", nullable = false)
    private MealAttendance attendance;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_status", nullable = false)
    private MealAttendance.AttendanceStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false)
    private MealAttendance.AttendanceStatus newStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by")
    private User changedBy;

    @Column(name = "change_reason", nullable = false)
    private String changeReason;

    @Column(name = "changed_at", insertable = false, updatable = false)
    private LocalDateTime changedAt;

    public Long getHistoryId() {
        return historyId;
    }

    public MealAttendance getAttendance() {
        return attendance;
    }

    public void setAttendance(MealAttendance attendance) {
        this.attendance = attendance;
    }

    public MealAttendance.AttendanceStatus getOldStatus() {
        return oldStatus;
    }

    public void setOldStatus(MealAttendance.AttendanceStatus oldStatus) {
        this.oldStatus = oldStatus;
    }

    public MealAttendance.AttendanceStatus getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(MealAttendance.AttendanceStatus newStatus) {
        this.newStatus = newStatus;
    }

    public User getChangedBy() {
        return changedBy;
    }

    public void setChangedBy(User changedBy) {
        this.changedBy = changedBy;
    }

    public String getChangeReason() {
        return changeReason;
    }

    public void setChangeReason(String changeReason) {
        this.changeReason = changeReason;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }
}
