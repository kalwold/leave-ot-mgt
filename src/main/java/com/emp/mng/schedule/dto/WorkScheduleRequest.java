package com.emp.mng.schedule.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class WorkScheduleRequest {

    @NotNull(message = "Department ID is required")
    private Long departmentId;

    @NotBlank(message = "Schedule name is required")
    private String name;

    @NotNull(message = "Effective start date is required")
    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    @NotNull(message = "Night overtime setting is required")
    private Boolean nightOvertimeEnabled = false;

    @NotNull(message = "Night overtime offset is required")
    @PositiveOrZero(message = "Night overtime offset cannot be negative")
    private Integer nightOvertimeStartOffsetMinutes = 0;

    @NotEmpty(message = "Schedule must contain weekday configurations")
    @Valid
    private List<WorkScheduleDayRequest> days;
}