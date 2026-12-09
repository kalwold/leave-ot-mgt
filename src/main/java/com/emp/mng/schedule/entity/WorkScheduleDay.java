package com.emp.mng.schedule.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "work_schedule_days", schema = "leave_overtime")
public class WorkScheduleDay {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "schedule_id", nullable = false)
    private WorkSchedule schedule;

    @Column(name = "iso_weekday", nullable = false)
    private Short isoWeekday;

    @Column(name = "is_working_day", nullable = false)
    private Boolean workingDay;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "end_time")
    private LocalTime endTime;

    @Column(name = "ends_next_day", nullable = false)
    private Boolean endsNextDay;

    @Column(name = "break_minutes", nullable = false)
    private Integer breakMinutes;

    @Column(name = "break_start_time")
    private LocalTime breakStartTime;

    @Column(name = "break_end_time")
    private LocalTime breakEndTime;

    @Column(
            name = "leave_day_fraction",
            nullable = false,
            precision = 4,
            scale = 2
    )
    private BigDecimal leaveDayFraction = BigDecimal.ONE;
}