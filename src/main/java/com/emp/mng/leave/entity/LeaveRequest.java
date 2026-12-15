
package com.emp.mng.leave.entity;

import com.emp.mng.employee.entity.Employee;
import com.emp.mng.user.entity.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "leave_requests", schema = "leave_overtime")
public class LeaveRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "leave_type_id", nullable = false)
    private LeaveType leaveType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_id", nullable = false)
    private LeavePolicy policy;

    @Column(name = "requested_start_date", nullable = false)
    private LocalDate requestedStartDate;

    @Column(name = "requested_end_date", nullable = false)
    private LocalDate requestedEndDate;

    @Column(name = "requested_days", nullable = false, precision = 10, scale = 2)
    private BigDecimal requestedDays;

    @Column(name = "verified_start_date")
    private LocalDate verifiedStartDate;

    @Column(name = "verified_end_date")
    private LocalDate verifiedEndDate;

    @Column(name = "approved_start_date")
    private LocalDate approvedStartDate;

    @Column(name = "approved_end_date")
    private LocalDate approvedEndDate;

    @Column(name = "approved_days", precision = 10, scale = 2)
    private BigDecimal approvedDays;

    @Column(name = "requested_comp_hours", precision = 10, scale = 2)
    private BigDecimal requestedCompHours;

    @Column(name = "approved_start_time")
    private LocalTime approvedStartTime;

    @Column(name = "approved_end_time")
    private LocalTime approvedEndTime;
    @Column(name = "approved_comp_hours", precision = 10, scale = 2)
    private BigDecimal approvedCompHours;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "compensatory_request_type", length = 20)
    private String compensatoryRequestType;

    @Column(name = "requested_start_time")
    private LocalTime requestedStartTime;

    @Column(name = "requested_end_time")
    private LocalTime requestedEndTime;

    @Column(nullable = false, length = 25)
    private String status = "DRAFT";
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submitted_by_user_id")
    private User submittedBy;

    @Column(name = "submitted_at")
    private OffsetDateTime submittedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private OffsetDateTime updatedAt;
}
