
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
import java.time.*;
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

    // =========================================================
    // 1. CALCULATE WORKING DAYS
    // =========================================================

    public BigDecimal calculateWorkingDays(
            Long departmentId,
            LocalDate startDate,
            LocalDate endDate
    ) {

        validateDateRange(startDate, endDate);

        List<Holiday> holidays =
                holidayRepository.findApplicableHolidays(
                        departmentId,
                        startDate,
                        endDate
                );

        Map<LocalDate, Holiday> holidayMap =
                createHolidayMap(holidays);

        Map<Long, Map<Short, WorkScheduleDay>> scheduleDaysCache =
                new HashMap<>();

        Map<LocalDate, WorkSchedule> scheduleCache =
                new HashMap<>();

        BigDecimal totalDays = BigDecimal.ZERO;

        for (LocalDate date = startDate;
             !date.isAfter(endDate);
             date = date.plusDays(1)) {

            Holiday holiday = holidayMap.get(date);

            // Skip holidays that are not working days.
            if (holiday != null) {

                if (Boolean.TRUE.equals(
                        holiday.getWorkingDayOverride())) {

                    // Preserve the existing holiday override rule.
                    totalDays = totalDays.add(BigDecimal.ONE);
                }

                continue;
            }

            WorkScheduleDay scheduleDay =
                    getScheduleDay(
                            departmentId,
                            date,
                            scheduleCache,
                            scheduleDaysCache
                    );

            if (!Boolean.TRUE.equals(scheduleDay.getWorkingDay())) {
                continue;
            }

            BigDecimal dayFraction =
                    scheduleDay.getLeaveDayFraction();

            if (dayFraction == null
                    || dayFraction.compareTo(BigDecimal.ZERO) < 0
                    || dayFraction.compareTo(BigDecimal.ONE) > 0
                    || dayFraction.compareTo(BigDecimal.ZERO) == 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid leave day fraction configured for " + date
                );
            }

            totalDays = totalDays.add(dayFraction);
        }

        return totalDays;
    }

    // =========================================================
    // 2. CALCULATE WORKING HOURS
    // =========================================================

    public BigDecimal calculateWorkingHours(
            Long departmentId,
            LocalDate startDate,
            LocalDate endDate
    ) {

        validateDateRange(startDate, endDate);

        List<Holiday> holidays =
                holidayRepository.findApplicableHolidays(
                        departmentId,
                        startDate,
                        endDate
                );

        Map<LocalDate, Holiday> holidayMap =
                createHolidayMap(holidays);

        Map<Long, Map<Short, WorkScheduleDay>> scheduleDaysCache =
                new HashMap<>();

        Map<LocalDate, WorkSchedule> scheduleCache =
                new HashMap<>();

        BigDecimal totalHours = BigDecimal.ZERO;

        for (LocalDate date = startDate;
             !date.isAfter(endDate);
             date = date.plusDays(1)) {

            Holiday holiday = holidayMap.get(date);

            if (holiday != null
                    && !Boolean.TRUE.equals(
                    holiday.getWorkingDayOverride())) {
                continue;
            }

            WorkScheduleDay scheduleDay =
                    getScheduleDay(
                            departmentId,
                            date,
                            scheduleCache,
                            scheduleDaysCache
                    );

            if (!Boolean.TRUE.equals(scheduleDay.getWorkingDay())
                    && holiday == null) {
                continue;
            }

            totalHours = totalHours.add(
                    calculateScheduledHours(date, scheduleDay)
            );
        }

        return totalHours;
    }

    // =========================================================
    // 3. CALCULATE HALF-DAY WORKING HOURS
    // =========================================================

    public BigDecimal calculateHalfDayWorkingHours(
            Long departmentId,
            LocalDate startDate,
            LocalDate endDate
    ) {

        BigDecimal totalHours =
                calculateWorkingHours(
                        departmentId,
                        startDate,
                        endDate
                );

        return totalHours.divide(
                BigDecimal.valueOf(2),
                2,
                RoundingMode.HALF_UP
        );
    }

    // =========================================================
    // 4. CALCULATE SCHEDULED HOURS FOR ONE DAY
    // =========================================================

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

        long grossMinutes =
                Duration.between(start, end).toMinutes();

        int breakMinutes =
                scheduleDay.getBreakMinutes() == null
                        ? 0
                        : scheduleDay.getBreakMinutes();

        if (breakMinutes < 0 || breakMinutes >= grossMinutes) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid break configuration for " + date
            );
        }

        long actualWorkingMinutes =
                grossMinutes - breakMinutes;

        return BigDecimal.valueOf(actualWorkingMinutes)
                .divide(
                        BigDecimal.valueOf(60),
                        2,
                        RoundingMode.HALF_UP
                );
    }

    // validates that the requested interval is inside the shift and does not overlap lunch.
    public BigDecimal calculateCustomWorkingHours(
            LocalDate date,
            Long departmentId,
            LocalTime requestedStart,
            LocalTime requestedEnd
    ) {
        if (requestedStart == null || requestedEnd == null
                || !requestedEnd.isAfter(requestedStart)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid requested time range"
            );
        }

        Map<LocalDate, WorkSchedule> scheduleCache = new HashMap<>();

        Map<Long, Map<Short, WorkScheduleDay>> scheduleDaysCache =
                new HashMap<>();

        WorkScheduleDay scheduleDay = getScheduleDay(
                departmentId,
                date,
                scheduleCache,
                scheduleDaysCache
        );

        if (!Boolean.TRUE.equals(scheduleDay.getWorkingDay())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The selected date is not a working day"
            );
        }

        if (requestedStart.isBefore(scheduleDay.getStartTime())
                || requestedEnd.isAfter(scheduleDay.getEndTime())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Requested hours must be within the scheduled working hours"
            );
        }

        long requestedMinutes =
                Duration.between(requestedStart, requestedEnd).toMinutes();

        long breakOverlapMinutes = 0;

        LocalTime breakStart = scheduleDay.getBreakStartTime();
        LocalTime breakEnd = scheduleDay.getBreakEndTime();

        if (breakStart != null && breakEnd != null) {

            LocalTime overlapStart =
                    requestedStart.isAfter(breakStart)
                            ? requestedStart
                            : breakStart;

            LocalTime overlapEnd =
                    requestedEnd.isBefore(breakEnd)
                            ? requestedEnd
                            : breakEnd;

            if (overlapEnd.isAfter(overlapStart)) {
                breakOverlapMinutes =
                        Duration.between(overlapStart, overlapEnd).toMinutes();
            }
        }

        long actualWorkingMinutes =
                requestedMinutes - breakOverlapMinutes;

        if (actualWorkingMinutes <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Requested interval contains no working hours"
            );
        }

        return BigDecimal.valueOf(actualWorkingMinutes)
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }
    // =========================================================
    // 5. RETRIEVE THE APPLICABLE DAILY SCHEDULE
    // =========================================================

    private WorkScheduleDay getScheduleDay(
            Long departmentId,
            LocalDate date,
            Map<LocalDate, WorkSchedule> scheduleCache,
            Map<Long, Map<Short, WorkScheduleDay>> scheduleDaysCache
    ) {

        WorkSchedule schedule =
                scheduleCache.computeIfAbsent(
                        date,
                        d -> workScheduleRepository
                                .findApplicableSchedule(departmentId, d)
                                .orElseThrow(() ->
                                        new ResponseStatusException(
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

        short weekday =
                (short) date.getDayOfWeek().getValue();

        WorkScheduleDay scheduleDay = days.get(weekday);

        if (scheduleDay == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Work schedule configuration missing for " + date
            );
        }

        return scheduleDay;
    }

    // =========================================================
    // 6. CREATE HOLIDAY MAP
    // =========================================================

    private Map<LocalDate, Holiday> createHolidayMap(
            List<Holiday> holidays
    ) {

        return holidays.stream()
                .collect(Collectors.toMap(
                        Holiday::getHolidayDate,
                        Function.identity(),
                        (first, second) ->
                                second.getDepartment() != null
                                        ? second
                                        : first
                ));
    }

    // =========================================================
    // 7. VALIDATE DATE RANGE
    // =========================================================

    private void validateDateRange(
            LocalDate startDate,
            LocalDate endDate
    ) {

        if (startDate == null || endDate == null
                || endDate.isBefore(startDate)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid leave date range"
            );
        }
    }

    public BigDecimal calculateAttendanceWorkingHours(
            Long departmentId,
            LocalDate attendanceDate,
            OffsetDateTime clockInAt,
            OffsetDateTime clockOutAt
    ) {
        if (clockInAt == null || clockOutAt == null) {
            return null;
        }

        ZoneId zone = ZoneId.of("Africa/Addis_Ababa");

        LocalDateTime clockIn = clockInAt
                .atZoneSameInstant(zone)
                .toLocalDateTime();

        LocalDateTime clockOut = clockOutAt
                .atZoneSameInstant(zone)
                .toLocalDateTime();

        if (!clockOut.isAfter(clockIn)) {
            throw new IllegalArgumentException(
                    "Clock-out must be after clock-in"
            );
        }
        Map<Long, Map<Short, WorkScheduleDay>> scheduleDaysCache =
                new HashMap<>();

        Map<LocalDate, WorkSchedule> scheduleCache =
                new HashMap<>();
        WorkScheduleDay scheduleDay =
                getScheduleDay(departmentId, attendanceDate,scheduleCache,scheduleDaysCache);

        long totalMinutes = Duration.between(clockIn, clockOut).toMinutes();

        long breakMinutes = 0;

        if (scheduleDay.getBreakStartTime() != null
                && scheduleDay.getBreakEndTime() != null) {

            LocalDateTime breakStart =
                    attendanceDate.atTime(scheduleDay.getBreakStartTime());

            LocalDateTime breakEnd =
                    attendanceDate.atTime(scheduleDay.getBreakEndTime());

            if (!breakEnd.isAfter(breakStart)) {
                breakEnd = breakEnd.plusDays(1);
            }

            LocalDateTime overlapStart =
                    clockIn.isAfter(breakStart) ? clockIn : breakStart;

            LocalDateTime overlapEnd =
                    clockOut.isBefore(breakEnd) ? clockOut : breakEnd;

            if (overlapEnd.isAfter(overlapStart)) {
                breakMinutes = Duration.between(
                        overlapStart,
                        overlapEnd
                ).toMinutes();
            }

        } else if (scheduleDay.getBreakMinutes() != null
                && scheduleDay.getBreakMinutes() > 0) {

            throw new IllegalStateException(
                    "Break start and end times must be configured "
                            + "to calculate attendance hours accurately"
            );
        }

        long workingMinutes = totalMinutes - breakMinutes;

        return BigDecimal.valueOf(workingMinutes)
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }
}





//package com.emp.mng.schedule.service;
//
//import com.emp.mng.schedule.entity.Holiday;
//import com.emp.mng.schedule.entity.WorkSchedule;
//import com.emp.mng.schedule.entity.WorkScheduleDay;
//import com.emp.mng.schedule.repository.HolidayRepository;
//import com.emp.mng.schedule.repository.WorkScheduleDayRepository;
//import com.emp.mng.schedule.repository.WorkScheduleRepository;
//import lombok.RequiredArgsConstructor;
//import org.springframework.http.HttpStatus;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Transactional;
//import org.springframework.web.server.ResponseStatusException;
//
//import java.math.BigDecimal;
//import java.time.LocalDate;
//import java.util.List;
//import java.util.Map;
//import java.util.function.Function;
//import java.util.stream.Collectors;
//
//@Service
//@RequiredArgsConstructor
//@Transactional(readOnly = true)
//public class LeaveDayCalculator {
//
//    private final WorkScheduleRepository workScheduleRepository;
//    private final WorkScheduleDayRepository workScheduleDayRepository;
//    private final HolidayRepository holidayRepository;
//
//    public BigDecimal calculateWorkingDays(
//            Long departmentId,
//            LocalDate startDate,
//            LocalDate endDate
//    ) {
//
//        if (startDate == null || endDate == null
//                || endDate.isBefore(startDate)) {
//            throw new ResponseStatusException(
//                    HttpStatus.BAD_REQUEST,
//                    "End date cannot be before start date"
//            );
//        }
//
//        List<Holiday> holidays =
//                holidayRepository.findApplicableHolidays(
//                        departmentId,
//                        startDate,
//                        endDate
//                );
//
//        Map<LocalDate, Holiday> holidayMap = holidays.stream()
//                .collect(Collectors.toMap(
//                        Holiday::getHolidayDate,
//                        Function.identity(),
//                        (first, second) ->
//                                second.getDepartment() != null
//                                        ? second : first
//                ));
//
//        Map<Long, Map<Short, WorkScheduleDay>> scheduleDaysCache =
//                new java.util.HashMap<>();
//
//        Map<LocalDate, WorkSchedule> scheduleCache =
//                new java.util.HashMap<>();
//
//        BigDecimal totalDays = BigDecimal.ZERO;
//
//        for (LocalDate date = startDate;
//             !date.isAfter(endDate);
//             date = date.plusDays(1)) {
//
//            Holiday holiday = holidayMap.get(date);
//
//            boolean holidayWorkingOverride =
//                    holiday != null
//                            && Boolean.TRUE.equals(
//                            holiday.getWorkingDayOverride()
//                    );
//            if (holiday != null && !holidayWorkingOverride) {
//                continue;
//            }
////            if (holiday != null) {
////                if (Boolean.TRUE.equals(holiday.getWorkingDayOverride())) {
////                    totalDays = totalDays.add(BigDecimal.ONE);
////                }
////                continue;
////            }
//
//            WorkSchedule schedule = scheduleCache.computeIfAbsent(
//                    date,
//                    d -> workScheduleRepository
//                            .findApplicableSchedule(departmentId, d)
//                            .orElseThrow(() -> new ResponseStatusException(
//                                    HttpStatus.NOT_FOUND,
//                                    "No work schedule found for " + d
//                            ))
//            );
//
//            Map<Short, WorkScheduleDay> days =
//                    scheduleDaysCache.computeIfAbsent(
//                            schedule.getId(),
//                            id -> workScheduleDayRepository
//                                    .findAllBySchedule_Id(id)
//                                    .stream()
//                                    .collect(Collectors.toMap(
//                                            WorkScheduleDay::getIsoWeekday,
//                                            Function.identity()
//                                    ))
//                    );
//
//            short weekday = (short) date.getDayOfWeek().getValue();
//
//            WorkScheduleDay scheduleDay = days.get(weekday);
//
//            if (scheduleDay == null) {
//                throw new ResponseStatusException(
//                        HttpStatus.NOT_FOUND,
//                        "Work schedule configuration missing for " + date
//                );
//            }
//
//            boolean workingDay = Boolean.TRUE.equals(scheduleDay.getWorkingDay());
//
//            if (!workingDay && !holidayWorkingOverride){
//                continue;
//            }
//
//            BigDecimal dayFraction;
//
//            if (workingDay){
//                dayFraction = scheduleDay.getLeaveDayFraction();
//            }else {
//                dayFraction = BigDecimal.ONE;
//            }
//
//            if (dayFraction == null
//                    || dayFraction.compareTo(BigDecimal.ZERO) < 0
//                    || dayFraction.compareTo(BigDecimal.ONE) > 0) {
//
//                throw new ResponseStatusException(
//                        HttpStatus.BAD_REQUEST,
//                        "Invalid leave day fraction configured for " + date
//                );
//            }
//
//            totalDays = totalDays.add(dayFraction);
////            if (Boolean.TRUE.equals(scheduleDay.getWorkingDay())) {
////                totalDays = totalDays.add(BigDecimal.ONE);
////            }
//        }
//
//        return totalDays;
//    }
//
//
//}
