package com.emp.mng.overtime.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@Setter
public class OvertimeRequestCreateRequest {
    private String overtimeType;

    private LocalDate workDate;

    private String overtimeCategoryCode;

    private OffsetDateTime expectedStartAt;

    private OffsetDateTime expectedEndAt;

    private String reason;
}


