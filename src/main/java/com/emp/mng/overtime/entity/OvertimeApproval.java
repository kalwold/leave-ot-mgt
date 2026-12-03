package com.emp.mng.overtime.entity;

import com.emp.mng.user.entity.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Entity
@Table(name = "overtime_approvals", schema = "leave_overtime")
@Getter
@Setter
public class OvertimeApproval {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "overtime_request_id", nullable = false)
    private OvertimeRequest overtimeRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "approver_user_id", nullable = false)
    private User approver;

    @Column(name = "verified_start_at", nullable = false)
    private OffsetDateTime verifiedStartAt;

    @Column(name = "verified_end_at", nullable = false)
    private OffsetDateTime verifiedEndAt;

    @Column(name = "verified_hours", nullable = false)
    private BigDecimal verifiedHours;

    @Column(nullable = false)
    private String decision;

    @Column(name = "compensation_method")
    private String compensationMethod;

    @Column(name = "calculation_method")
    private String calculationMethod;

    @Column(columnDefinition = "TEXT")
    private String comments;

    @Column(name = "decided_at", nullable = false,
            insertable = false, updatable = false)
    private OffsetDateTime decidedAt;
}