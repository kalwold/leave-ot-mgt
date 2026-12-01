
package com.emp.mng.leave.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class LeaveBalanceResponse {

    private Long employeeId;

    private Long leaveTypeId;

    private String leaveTypeCode;

    private String leaveTypeName;

    private BigDecimal totalAccrued;

    private BigDecimal totalUsed;

    private BigDecimal totalExpired;

    private BigDecimal totalAdjusted;

    private BigDecimal availableBalance;
}

