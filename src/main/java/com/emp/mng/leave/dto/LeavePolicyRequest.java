package com.emp.mng.leave.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class LeavePolicyRequest {

    @NotNull
    private Long leaveTypeId;

    @NotNull
    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    @NotNull
    private Boolean paid;

    @DecimalMin("0.0")
    private BigDecimal entitlementDays;

    @DecimalMin("0.0")
    private BigDecimal maxDaysPerRequest;

    @NotNull
    private Boolean accrualEnabled;

    @Size(max = 20)
    private String accrualFrequency;

    @Min(1)
    @Max(31)
    private Integer accrualDay;

    @Size(max = 30)
    private String accrualStartRule;

    @DecimalMin("0.0")
    private BigDecimal maximumBalanceDays;

    @DecimalMin("0.0")
    private BigDecimal carryForwardDays;

    @Min(1)
    private Integer expiryMonths;

    @Min(1)
    private Integer carryForwardExpiryMonths;

    @NotNull
    private Boolean requiresAttachment;

    @NotNull
    private Boolean requiresHrVerification;

    @NotNull
    private Boolean excessReviewRequired;

    @NotBlank
    @Size(max = 30)
    private String approvalMode;

    private Long designatedApproverUserId;

    @NotBlank
    private String eligibilityRules;
}
