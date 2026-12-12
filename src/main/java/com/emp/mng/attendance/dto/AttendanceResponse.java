package com.emp.mng.attendance.dto;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@Builder
public class AttendanceResponse {

    private Long id;

    private Long employeeId;

    private String employeeNumber;

    private String employeeName;

    private Long departmentId;

    private String departmentName;

    private LocalDate attendanceDate;

    private OffsetDateTime clockInAt;

    private OffsetDateTime clockOutAt;

    private BigDecimal totalWorkingHours;

    private String source;

    private String remarks;

    private String createdByUsername;

    private OffsetDateTime createdAt;

    private OffsetDateTime updatedAt;
}