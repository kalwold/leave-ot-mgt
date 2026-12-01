package com.emp.mng.leave.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@Setter
public class LeaveAllocationResponse {

    private Long transactionId;

    private Long employeeId;

    private Long leaveTypeId;

    private String leaveTypeCode;

    private String leaveTypeName;

    private Long policyId;

    private String transactionType;

    private BigDecimal quantity;

    private LocalDate transactionDate;

    private LocalDate expiresOn;

    private String description;

    private String createdByUsername;

    private OffsetDateTime createdAt;
}