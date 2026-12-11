package com.emp.mng.overtime.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Entity
@Table(name = "overtime_compensations", schema = "leave_overtime")
@Getter
@Setter
public class OvertimeCompensation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "overtime_request_id", nullable = false,  unique = true)
    private OvertimeRequest overtimeRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "overtime_approval_id", nullable = false)
    private OvertimeApproval overtimeApproval;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "overtime_category_id", nullable = false)
    private OvertimeCategory overtimeCategory;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "overtime_policy_id", nullable = false)
    private OvertimePolicy overtimePolicy;

    @Column(name = "segment_start_at", nullable = false)
    private OffsetDateTime segmentStartAt;

    @Column(name = "segment_end_at", nullable = false)
    private OffsetDateTime segmentEndAt;

    @Column(name = "compensation_method", nullable = false)
    private String compensationMethod;

    @Column(name = "calculation_method")
    private String calculationMethod;

    @Column(name = "approved_hours", nullable = false)
    private BigDecimal approvedHours;

    @Column(name = "salary_component_snapshot")
    private String salaryComponentSnapshot;

    @Column(name = "salary_amount_snapshot")
    private BigDecimal salaryAmountSnapshot;

    @Column(name = "monthly_hours_divisor_snapshot")
    private BigDecimal monthlyHoursDivisorSnapshot;

    @Column(name = "fixed_hourly_rate_snapshot")
    private BigDecimal fixedHourlyRateSnapshot;

    @Column(name = "payment_multiplier_snapshot")
    private BigDecimal paymentMultiplierSnapshot;

    @Column(name = "compensatory_multiplier_snapshot")
    private BigDecimal compensatoryMultiplierSnapshot;

    @Column(name = "calculated_hourly_rate")
    private BigDecimal calculatedHourlyRate;

    @Column(name = "payment_amount", nullable = false)
    private BigDecimal paymentAmount = BigDecimal.ZERO;

    @Column(name = "compensatory_hours", nullable = false)
    private BigDecimal compensatoryHours = BigDecimal.ZERO;

    @Column(name = "payment_status", nullable = false)
    private String paymentStatus = "NOT_APPLICABLE";

    @Column(name = "payroll_reference")
    private String payrollReference;

    @Column(name = "exported_at")
    private OffsetDateTime exportedAt;

    @Column(name = "paid_at")
    private OffsetDateTime paidAt;

    @Column(name = "created_at", nullable = false,
            insertable = false, updatable = false)
    private OffsetDateTime createdAt;
}