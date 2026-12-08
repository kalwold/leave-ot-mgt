package com.emp.mng.schedule.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
public class WorkScheduleResponse {

    private Long id;

    private Long departmentId;

    private String name;

    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    private Boolean nightOvertimeEnabled;

    private Integer nightOvertimeStartOffsetMinutes;

    private Boolean active;

    private List<DayResponse> days;

    @Getter
    @Setter
    public static class DayResponse {

        private Long id;

        private Short isoWeekday;

        private Boolean workingDay;

        private String startTime;

        private String endTime;

        private Boolean endsNextDay;

        private Integer breakMinutes;

        private BigDecimal leaveDayFraction;
    }
}


