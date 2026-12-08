package com.emp.mng.schedule.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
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

    @NotNull(message = "Leave day fraction is required")
    @DecimalMin(value = "0.00", message = "Minimum leave fraction is 0")
    @DecimalMax(value = "1.00", message = "Maximum leave fraction is 1")
    @Digits(integer = 1, fraction = 2)
    private BigDecimal leaveDayFraction;
}