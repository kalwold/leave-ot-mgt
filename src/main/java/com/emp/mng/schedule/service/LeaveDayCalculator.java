
package com.emp.mng.schedule.service;

import com.emp.mng.schedule.entity.Holiday;
import com.emp.mng.schedule.entity.WorkSchedule;
import com.emp.mng.schedule.entity.WorkScheduleDay;
import com.emp.mng.schedule.repository.HolidayRepository;
import com.emp.mng.schedule.repository.WorkScheduleDayRepository;
import com.emp.mng.schedule.repository.WorkScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LeaveDayCalculator {

    private final WorkScheduleRepository workScheduleRepository;
    private final WorkScheduleDayRepository workScheduleDayRepository;
    private final HolidayRepository holidayRepository;

    public BigDecimal calculateWorkingDays(
            Long departmentId,
            LocalDate startDate,
            LocalDate endDate
    ) {

        if (endDate.isBefore(startDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "End date cannot be before start date"
            );
        }

        List<Holiday> holidays =
                holidayRepository.findApplicableHolidays(
                        departmentId,
                        startDate,
                        endDate
                );

        Map<LocalDate, Holiday> holidayMap = holidays.stream()
                .collect(Collectors.toMap(
                        Holiday::getHolidayDate,
                        Function.identity(),
                        (first, second) ->
                                second.getDepartment() != null
                                        ? second : first
                ));

        Map<Long, Map<Short, WorkScheduleDay>> scheduleDaysCache =
                new HashMap<>();

        Map<LocalDate, WorkSchedule> scheduleCache =
                new HashMap<>();

        BigDecimal totalDays = BigDecimal.ZERO;

        for (LocalDate date = startDate;
             !date.isAfter(endDate);
             date = date.plusDays(1)) {

            Holiday holiday = holidayMap.get(date);

            if (holiday != null) {
                if (Boolean.TRUE.equals(holiday.getWorkingDayOverride())) {
                    totalDays = totalDays.add(BigDecimal.ONE);
                }
                continue;
            }

            WorkSchedule schedule = scheduleCache.computeIfAbsent(
                    date,
                    d -> workScheduleRepository
                            .findApplicableSchedule(departmentId, d)
                            .orElseThrow(() -> new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "No work schedule found for " + d
                            ))
            );

            Map<Short, WorkScheduleDay> days =
                    scheduleDaysCache.computeIfAbsent(
                            schedule.getId(),
                            id -> workScheduleDayRepository
                                    .findAllBySchedule_Id(id)
                                    .stream()
                                    .collect(Collectors.toMap(
                                            WorkScheduleDay::getIsoWeekday,
                                            Function.identity()
                                    ))
                    );

            short weekday = (short) date.getDayOfWeek().getValue();

            WorkScheduleDay scheduleDay = days.get(weekday);

            if (scheduleDay == null) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Work schedule configuration missing for " + date
                );
            }

            if (Boolean.TRUE.equals(scheduleDay.getWorkingDay())) {
                totalDays = totalDays.add(BigDecimal.ONE);
            }
        }

        return totalDays;
    }
    public BigDecimal calculateWorkingHours(
            Long departmentId,
            LocalDate startDate,
            LocalDate endDate
    ) {

        if (startDate == null || endDate == null
                || endDate.isBefore(startDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid working hours date range"
            );
        }

        List<Holiday> holidays =
                holidayRepository.findApplicableHolidays(
                        departmentId,
                        startDate,
                        endDate
                );

        Map<LocalDate, Holiday> holidayMap = holidays.stream()
                .collect(Collectors.toMap(
                        Holiday::getHolidayDate,
                        Function.identity(),
                        (first, second) ->
                                second.getDepartment() != null
                                        ? second : first
                ));

        Map<Long, Map<Short, WorkScheduleDay>> scheduleDaysCache =
                new HashMap<>();

        Map<LocalDate, WorkSchedule> scheduleCache =
                new HashMap<>();

        BigDecimal totalHours = BigDecimal.ZERO;

        for (LocalDate date = startDate;
             !date.isAfter(endDate);
             date = date.plusDays(1)) {

            Holiday holiday = holidayMap.get(date);

            boolean holidayWorkingOverride =
                    holiday != null
                            && Boolean.TRUE.equals(
                            holiday.getWorkingDayOverride()
                    );

            // Skip holidays that are not designated working days.
            if (holiday != null && !holidayWorkingOverride) {
                continue;
            }

            WorkSchedule schedule = scheduleCache.computeIfAbsent(
                    date,
                    d -> workScheduleRepository
                            .findApplicableSchedule(departmentId, d)
                            .orElseThrow(() -> new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "No work schedule found for " + d
                            ))
            );

            Map<Short, WorkScheduleDay> days =
                    scheduleDaysCache.computeIfAbsent(
                            schedule.getId(),
                            id -> workScheduleDayRepository
                                    .findAllBySchedule_Id(id)
                                    .stream()
                                    .collect(Collectors.toMap(
                                            WorkScheduleDay::getIsoWeekday,
                                            Function.identity()
                                    ))
                    );

            short weekday = (short) date.getDayOfWeek().getValue();

            WorkScheduleDay scheduleDay = days.get(weekday);

            if (scheduleDay == null) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Work schedule configuration missing for " + date
                );
            }

            boolean workingDay =
                    Boolean.TRUE.equals(scheduleDay.getWorkingDay());

            if (!workingDay && !holidayWorkingOverride) {
                continue;
            }

            totalHours = totalHours.add(
                    calculateScheduledHours(date, scheduleDay)
            );
        }

        return totalHours;
    }

    public BigDecimal calculateHalfDayWorkingHours(
            Long departmentId,
            LocalDate startDate,
            LocalDate endDate
    ) {

        return calculateWorkingHours(
                departmentId,
                startDate,
                endDate
        ).divide(
                BigDecimal.valueOf(2),
                2,
                RoundingMode.HALF_UP
        );
    }

    private BigDecimal calculateScheduledHours(
            LocalDate date,
            WorkScheduleDay scheduleDay
    ) {

        if (scheduleDay.getStartTime() == null
                || scheduleDay.getEndTime() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Working hours are not configured for " + date
            );
        }

        LocalDateTime start =
                date.atTime(scheduleDay.getStartTime());

        LocalDateTime end =
                date.atTime(scheduleDay.getEndTime());

        if (Boolean.TRUE.equals(scheduleDay.getEndsNextDay())) {
            end = end.plusDays(1);
        }

        if (!end.isAfter(start)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid work schedule times for " + date
            );
        }

        long grossMinutes = Duration.between(start, end).toMinutes();

        int breakMinutes = scheduleDay.getBreakMinutes() == null
                ? 0 : scheduleDay.getBreakMinutes();

        if (breakMinutes < 0 || breakMinutes > grossMinutes) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid break configuration for " + date
            );
        }

        long actualWorkingMinutes = grossMinutes - breakMinutes;

        return BigDecimal.valueOf(actualWorkingMinutes)
                .divide(
                        BigDecimal.valueOf(60),
                        2,
                        RoundingMode.HALF_UP
                );
    }
}
