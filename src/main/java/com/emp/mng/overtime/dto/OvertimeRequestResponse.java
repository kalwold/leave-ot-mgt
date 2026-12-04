package com.emp.mng.overtime.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@Setter
public class OvertimeRequestResponse {

    private Long id;

    private Long employeeId;

    private String employeeNo;

    private String employeeName;

    private String overtimeType;

    private LocalDate workDate;

    private OffsetDateTime expectedStartAt;

    private OffsetDateTime expectedEndAt;

    private OffsetDateTime actualStartAt;

    private OffsetDateTime actualEndAt;

    private BigDecimal requestedHours;

    private BigDecimal verifiedHours;

    private String reason;

    private String status;

    private OffsetDateTime submittedAt;

    private OffsetDateTime completedAt;

    private OffsetDateTime createdAt;
}