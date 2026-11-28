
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
import java.time.LocalDate;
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
                new java.util.HashMap<>();

        Map<LocalDate, WorkSchedule> scheduleCache =
                new java.util.HashMap<>();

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
}
