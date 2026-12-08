package com.emp.mng.leave.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@Setter
public class LeaveApprovalResponse {

    private Long id;

    private Long leaveRequestId;

    private Long approverUserId;

    private String approverUsername;

    private Integer approvalStep;

    private String decision;

    private LocalDate approvedStartDate;

    private LocalDate approvedEndDate;

    private BigDecimal approvedDays;

    private BigDecimal approvedCompHours;

    private String comments;

    private OffsetDateTime decidedAt;
}