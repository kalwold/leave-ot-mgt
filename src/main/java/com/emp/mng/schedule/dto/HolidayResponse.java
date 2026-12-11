
package com.emp.mng.schedule.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@Setter
public class HolidayResponse {

    private Long id;

    private Long departmentId;

    private String departmentName;

    private LocalDate holidayDate;

    private String name;

    private String description;

    private Boolean workingDayOverride;

    private Long createdBy;

    private OffsetDateTime createdAt;
}
