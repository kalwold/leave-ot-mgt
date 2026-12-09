package com.emp.mng.overtime.entity;

import com.emp.mng.employee.entity.Employee;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "overtime_requests", schema = "leave_overtime")
@Getter
@Setter
public class OvertimeRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    // Kept as an ID for now; no AttendanceRecord entity is required.
    @Column(name = "attendance_record_id")
    private Long attendanceRecordId;

    @Column(name = "overtime_type", nullable = false)
    private String overtimeType;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(name = "expected_start_at")
    private OffsetDateTime expectedStartAt;

    @Column(name = "expected_end_at")
    private OffsetDateTime expectedEndAt;

    @Column(name = "actual_start_at")
    private OffsetDateTime actualStartAt;

    @Column(name = "actual_end_at")
    private OffsetDateTime actualEndAt;

    @Column(name = "requested_hours")
    private BigDecimal requestedHours;

    @Column(name = "verified_hours")
    private BigDecimal verifiedHours;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "overtime_category_id", nullable = false)
    private OvertimeCategory overtimeCategory;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(nullable = false)
    private String status = "DRAFT";

    @Column(name = "submitted_at")
    private OffsetDateTime submittedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @Column(name = "created_at",
            nullable = false,
            insertable = false,
            updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at",
            nullable = false,
            insertable = false,
            updatable = false)
    private OffsetDateTime updatedAt;
}