package com.emp.mng.leave.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class LeaveAllocationRequest {

    private Long employeeId;

    private Long leaveTypeId;

    private Long policyId;

    private BigDecimal quantity;

    private LocalDate transactionDate;

    private LocalDate expiresOn;

    private String description;
}