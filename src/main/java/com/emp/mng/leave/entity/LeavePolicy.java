package com.emp.mng.leave.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "leave_policies", schema = "leave_overtime")
@Getter
@Setter
@NoArgsConstructor
public class LeavePolicy {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "leave_type_id", nullable = false)
    private LeaveType leaveType;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "is_paid", nullable = false)
    private Boolean paid;

    @Column(name = "entitlement_days")
    private BigDecimal entitlementDays;

    @Column(name = "max_days_per_request")
    private BigDecimal maxDaysPerRequest;

    @Column(name = "accrual_enabled", nullable = false)
    private Boolean accrualEnabled;

    @Column(name = "accrual_frequency", length = 20)
    private String accrualFrequency;

    @Column(name = "accrual_day")
    private Integer accrualDay;

    @Column(name = "accrual_start_rule", length = 30)
    private String accrualStartRule;

    @Column(name = "maximum_balance_days")
    private BigDecimal maximumBalanceDays;

    @Column(name = "carry_forward_days")
    private BigDecimal carryForwardDays;

    @Column(name = "expiry_months")
    private Integer expiryMonths;

    @Column(name = "carry_forward_expiry_months")
    private Integer carryForwardExpiryMonths;

    @Column(name = "requires_attachment", nullable = false)
    private Boolean requiresAttachment;

    @Column(name = "requires_hr_verification", nullable = false)
    private Boolean requiresHrVerification;

    @Column(name = "excess_review_required", nullable = false)
    private Boolean excessReviewRequired;

    @Column(name = "approval_mode", nullable = false, length = 30)
    private String approvalMode;

    @Column(name = "designated_approver_user_id")
    private Long designatedApproverUserId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "eligibility_rules", nullable = false, columnDefinition = "jsonb")
    private String eligibilityRules;

    @Column(name = "is_active", nullable = false)
    private Boolean active;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(
            name = "created_at",
            nullable = false,
            insertable = false,
            updatable = false
    )
    private OffsetDateTime createdAt;
}
