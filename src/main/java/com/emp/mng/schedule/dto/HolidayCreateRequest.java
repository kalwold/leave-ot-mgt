
package com.emp.mng.schedule.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class HolidayCreateRequest {

    private Long departmentId;

    private LocalDate holidayDate;

    private String name;

    private String description;

    private Boolean workingDayOverride;
}
