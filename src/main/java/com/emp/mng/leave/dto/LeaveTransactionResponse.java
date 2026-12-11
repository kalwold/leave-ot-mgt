
package com.emp.mng.leave.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@Setter
public class LeaveTransactionResponse {

    private Long id;

    private Long employeeId;
    private String employeeNo;
    private String employeeName;

    private Long leaveTypeId;
    private String leaveTypeCode;
    private String leaveTypeName;
    private String balanceUnit;

    private String transactionType;
    private String adjustmentEffect;

    private BigDecimal quantity;

    private LocalDate transactionDate;
    private LocalDate expiresOn;

    private Long leaveRequestId;
    private Long sourceTransactionId;
    private Long overtimeCompensationId;

    private String description;

    private Long createdByUserId;
    private String createdByUsername;

    private OffsetDateTime createdAt;
}
