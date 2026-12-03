package com.emp.mng.leave.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record LeaveCarryForwardBatchResponse(
        Long batchId,
        LocalDate leaveYearStart,
        LocalDate leaveYearEnd,
        String status,
        String createdByUsername,
        String confirmedByUsername,
        OffsetDateTime createdAt,
        OffsetDateTime confirmedAt,
        List<Item> items
) {

    public record Item(
            Long itemId,
            Long employeeId,
            String employeeNo,
            String employeeName,
            Long sourceTransactionId,
            BigDecimal eligibleDays,
            BigDecimal carryForwardDays,
            BigDecimal expiredDays,
            LocalDate newExpiryDate
    ) {
    }
}