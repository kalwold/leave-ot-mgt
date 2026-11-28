package com.emp.mng.leave.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Setter
@Getter
public class LeaveRequestResponse {

    private Long id;

    private Long employeeId;
    private String employeeNo;
    private String employeeName;

    private Long submittedByUserId;
    private String submittedByUsername;
    private String submittedByEmployeeName;

    private Long leaveTypeId;
    private String leaveTypeCode;
    private String leaveTypeName;

    private Long policyId;

    private LocalDate requestedStartDate;
    private LocalDate requestedEndDate;
    private BigDecimal requestedDays;

    private LocalDate verifiedStartDate;
    private LocalDate verifiedEndDate;

    private LocalDate approvedStartDate;
    private LocalDate approvedEndDate;
    private BigDecimal approvedDays;

    private BigDecimal requestedCompHours;
    private BigDecimal approvedCompHours;

    private String reason;
    private String status;

    private OffsetDateTime submittedAt;
    private OffsetDateTime completedAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
