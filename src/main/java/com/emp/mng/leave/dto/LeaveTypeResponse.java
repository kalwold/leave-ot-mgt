package com.emp.mng.leave.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.OffsetDateTime;
@Getter
@AllArgsConstructor
public class LeaveTypeResponse {
    private Long id;
    private String code;
    private String name;
    private String balanceUnit;
    private Boolean paid;
    private Boolean allowHalfDay;
    private Boolean active;
    private OffsetDateTime createdAt;
}
