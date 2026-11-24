package com.emp.mng.leave.dto;

import lombok.Getter;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@AllArgsConstructor
public class LeavePolicyResponse {

    private Long id;

    private Long leaveTypeId;
    private String leaveTypeCode;
    private String leaveTypeName;

    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;

    private Boolean paid;

    private BigDecimal entitlementDays;
    private BigDecimal maxDaysPerRequest;

    private Boolean accrualEnabled;
    private String accrualFrequency;
    private Integer accrualDay;
    private String accrualStartRule;

    private BigDecimal maximumBalanceDays;
    private BigDecimal carryForwardDays;

    private Integer expiryMonths;
    private Integer carryForwardExpiryMonths;

    private Boolean requiresAttachment;
    private Boolean requiresHrVerification;
    private Boolean excessReviewRequired;

    private String approvalMode;
    private Long designatedApproverUserId;

    private String eligibilityRules;

    private Boolean active;
    private Long createdBy;
    private OffsetDateTime createdAt;
}

