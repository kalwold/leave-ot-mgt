package com.emp.mng.attendance.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@Setter
public class AttendanceCreateRequest {

    private Long employeeId;

    private LocalDate attendanceDate;

    private OffsetDateTime clockInAt;

    private OffsetDateTime clockOutAt;

    private String remarks;
}