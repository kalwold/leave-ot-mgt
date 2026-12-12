package com.emp.mng.attendance.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
public class AttendanceUpdateRequest {

    private OffsetDateTime clockInAt;

    private OffsetDateTime clockOutAt;

    private String remarks;
}