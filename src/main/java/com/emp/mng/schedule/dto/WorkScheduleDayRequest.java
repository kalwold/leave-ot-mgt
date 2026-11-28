package com.emp.mng.schedule.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
public class WorkScheduleDayRequest {

    @NotNull(message = "Weekday is required")
    @Min(value = 1, message = "Weekday must be between 1 and 7")
    @Max(value = 7, message = "Weekday must be between 1 and 7")
    private Short isoWeekday;

    @NotNull(message = "Working day status is required")
    private Boolean workingDay;

    private LocalTime startTime;

    private LocalTime endTime;

    private Boolean endsNextDay = false;

    private Integer breakMinutes = 0;
}