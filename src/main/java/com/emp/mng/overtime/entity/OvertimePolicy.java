package com.emp.mng.overtime.entity;

import com.emp.mng.user.entity.User;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "overtime_policies", schema = "leave_overtime")
@Getter
@Setter
public class OvertimePolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "overtime_category_id", nullable = false)
    private OvertimeCategory overtimeCategory;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "allow_fixed_rate", nullable = false)
    private Boolean allowFixedRate = true;

    @Column(name = "allow_salary_based", nullable = false)
    private Boolean allowSalaryBased = true;

    @Column(name = "fixed_hourly_rate")
    private BigDecimal fixedHourlyRate;

    @Column(name = "salary_component", nullable = false)
    private String salaryComponent = "BASIC";

    @Column(name = "monthly_hours_divisor")
    private BigDecimal monthlyHoursDivisor;

    @Column(name = "payment_multiplier", nullable = false)
    private BigDecimal paymentMultiplier;

    @Column(name = "compensatory_multiplier", nullable = false)
    private BigDecimal compensatoryMultiplier;

    @Column(nullable = false)
    private Integer priority = 1;

    @Column(name = "is_active", nullable = false)
    private Boolean active = true;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "created_at", nullable = false,
            insertable = false, updatable = false)
    private OffsetDateTime createdAt;
    @Column(name = "allow_compensatory", nullable = false)
    private Boolean allowCompensatory = false;
}