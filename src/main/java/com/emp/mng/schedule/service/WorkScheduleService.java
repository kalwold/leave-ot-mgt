package com.emp.mng.schedule.service;

import com.emp.mng.department.entity.Department;
import com.emp.mng.department.repository.DepartmentRepository;
import com.emp.mng.schedule.dto.WorkScheduleDayRequest;
import com.emp.mng.schedule.dto.WorkScheduleRequest;
import com.emp.mng.schedule.dto.WorkScheduleResponse;
import com.emp.mng.schedule.entity.WorkSchedule;
import com.emp.mng.schedule.entity.WorkScheduleDay;
import com.emp.mng.schedule.repository.WorkScheduleDayRepository;
import com.emp.mng.schedule.repository.WorkScheduleRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WorkScheduleService {

    private final WorkScheduleRepository workScheduleRepository;
    private final WorkScheduleDayRepository workScheduleDayRepository;
    private final DepartmentRepository departmentRepository;

    public WorkSchedule getApplicableSchedule(
            Long departmentId,
            LocalDate targetDate) {

        return workScheduleRepository.findApplicableSchedule(
                departmentId, targetDate
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "No applicable work schedule found for this department and date"
        ));
    }

    @Transactional
    public Long createSchedule(WorkScheduleRequest request) {

        // 1. Validate effective dates
        if (request.getEffectiveTo() != null
                && request.getEffectiveTo().isBefore(request.getEffectiveFrom())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Effective end date cannot be before effective start date"
            );
        }

        // 2. Check department
        Department department = departmentRepository.findById(
                request.getDepartmentId()
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Department not found"
        ));

        // 3. Prevent overlapping schedules
        if (workScheduleRepository.existsOverlappingSchedule(
                request.getDepartmentId(),
                request.getEffectiveFrom(),
                request.getEffectiveTo())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An active work schedule already exists for this department during the requested dates"
            );
        }

        // 4. Validate weekday configurations
        List<WorkScheduleDayRequest> days = request.getDays();

        if (days.size() != 7) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A work schedule must contain exactly seven weekday configurations"
            );
        }

        Set<Short> weekdays = new HashSet<>();

        for (WorkScheduleDayRequest day : days) {

            if (day.getIsoWeekday() == null
                    || day.getIsoWeekday() < 1
                    || day.getIsoWeekday() > 7
                    || !weekdays.add(day.getIsoWeekday())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Weekdays must contain each value from 1 to 7 exactly once"
                );
            }

            validateScheduleDay(day);
        }

        // 5. Create schedule
        WorkSchedule schedule = new WorkSchedule();

        schedule.setDepartment(department);
        schedule.setName(request.getName().trim());
        schedule.setEffectiveFrom(request.getEffectiveFrom());
        schedule.setEffectiveTo(request.getEffectiveTo());
        schedule.setNightOvertimeEnabled(request.getNightOvertimeEnabled());
        schedule.setNightOvertimeStartOffsetMinutes(
                request.getNightOvertimeStartOffsetMinutes()
        );
        schedule.setActive(true);

        WorkSchedule savedSchedule = workScheduleRepository.save(schedule);

        // 6. Create weekday records
        List<WorkScheduleDay> scheduleDays = days.stream()
                .map(dayRequest -> {

                    WorkScheduleDay day = new WorkScheduleDay();

                    day.setSchedule(savedSchedule);
                    day.setIsoWeekday(dayRequest.getIsoWeekday());
                    day.setWorkingDay(dayRequest.getWorkingDay());
                    day.setLeaveDayFraction( dayRequest.getLeaveDayFraction());
                    if (Boolean.TRUE.equals(dayRequest.getWorkingDay())) {
                        day.setStartTime(dayRequest.getStartTime());
                        day.setEndTime(dayRequest.getEndTime());
                        day.setEndsNextDay(
                                Boolean.TRUE.equals(dayRequest.getEndsNextDay())
                        );
                        day.setBreakMinutes(dayRequest.getBreakMinutes());
                    } else {
                        day.setStartTime(null);
                        day.setEndTime(null);
                        day.setEndsNextDay(false);
                        day.setBreakMinutes(0);
                    }

                    return day;
                })
                .toList();

        workScheduleDayRepository.saveAll(scheduleDays);

        return savedSchedule.getId();
    }

    private void validateScheduleDay(WorkScheduleDayRequest day) {

        BigDecimal fraction = day.getLeaveDayFraction();
        if (fraction == null
                || fraction.compareTo(BigDecimal.ZERO) < 0
                || fraction.compareTo(BigDecimal.ONE) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Leave day fraction must be between 0 and 1"
            );
        }

        if (!Boolean.TRUE.equals(day.getWorkingDay())) {

            if (fraction.compareTo(BigDecimal.ZERO) != 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Non-working days must have a leave day fraction of 0"
                );
            }

            return;
        }

        if (fraction.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Working days must have a leave day fraction greater than 0"
            );
        }


        if (day.getStartTime() == null || day.getEndTime() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Working days must have start and end times"
            );
        }

        if (day.getBreakMinutes() == null || day.getBreakMinutes() < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Break minutes cannot be negative or null"
            );
        }

        boolean endsNextDay = Boolean.TRUE.equals(day.getEndsNextDay());

        if (!endsNextDay && !day.getEndTime().isAfter(day.getStartTime())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "End time must be after start time for a same-day shift"
            );
        }

        if (endsNextDay && !day.getEndTime().isBefore(day.getStartTime())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "End time must be before start time for an overnight shift"
            );
        }

        long shiftMinutes = Duration.between(
                day.getStartTime(),
                day.getEndTime()
        ).toMinutes();

        if (endsNextDay) {
            shiftMinutes += 24 * 60;
        }

        if (day.getBreakMinutes() >= shiftMinutes) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Break duration must be shorter than the shift duration"
            );
        }
    }

    @Transactional
    public Long updateSchedule(
            Long scheduleId,
            WorkScheduleRequest request
    ) {

        // 1. Find existing schedule
        WorkSchedule schedule =
                workScheduleRepository.findById(scheduleId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Work schedule not found"
                        ));

        // 2. Validate effective dates
        if (request.getEffectiveFrom() == null
                || (request.getEffectiveTo() != null
                && request.getEffectiveTo().isBefore(
                request.getEffectiveFrom()))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid schedule effective dates"
            );
        }

        // 3. Retrieve department
        Department department = departmentRepository.findById(
                request.getDepartmentId()
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Department not found"
        ));

        // 4. Prevent overlapping schedules, excluding this schedule
        if (workScheduleRepository.existsOverlappingScheduleExcludingId(
                request.getDepartmentId(),
                request.getEffectiveFrom(),
                request.getEffectiveTo(),
                scheduleId
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Another active work schedule already exists for this department during these dates"
            );
        }

        // 5. Validate weekday configurations
        List<WorkScheduleDayRequest> days = request.getDays();

        if (days == null || days.size() != 7) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A work schedule must contain exactly seven weekday configurations"
            );
        }

        Set<Short> weekdays = new HashSet<>();

        for (WorkScheduleDayRequest day : days) {

            if (day.getIsoWeekday() == null
                    || day.getIsoWeekday() < 1
                    || day.getIsoWeekday() > 7
                    || !weekdays.add(day.getIsoWeekday())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Weekdays must contain each value from 1 to 7 exactly once"
                );
            }

            validateScheduleDay(day);
        }

        // 6. Update existing schedule information
        schedule.setDepartment(department);
        schedule.setName(request.getName().trim());
        schedule.setEffectiveFrom(request.getEffectiveFrom());
        schedule.setEffectiveTo(request.getEffectiveTo());
        schedule.setNightOvertimeEnabled(
                request.getNightOvertimeEnabled()
        );
        schedule.setNightOvertimeStartOffsetMinutes(
                request.getNightOvertimeStartOffsetMinutes()
        );

        WorkSchedule savedSchedule =
                workScheduleRepository.save(schedule);

        // 7. Remove previous weekday configurations
        workScheduleDayRepository.deleteAllBySchedule_Id(scheduleId);
        workScheduleDayRepository.flush();

        // 8. Save updated weekday configurations
        List<WorkScheduleDay> updatedDays = days.stream()
                .map(dayRequest -> {

                    WorkScheduleDay day = new WorkScheduleDay();

                    day.setSchedule(savedSchedule);
                    day.setIsoWeekday(dayRequest.getIsoWeekday());
                    day.setWorkingDay(dayRequest.getWorkingDay());

                    day.setLeaveDayFraction(
                            dayRequest.getLeaveDayFraction()
                    );

                    if (Boolean.TRUE.equals(dayRequest.getWorkingDay())) {

                        day.setStartTime(dayRequest.getStartTime());
                        day.setEndTime(dayRequest.getEndTime());

                        day.setEndsNextDay(
                                Boolean.TRUE.equals(dayRequest.getEndsNextDay())
                        );

                        day.setBreakMinutes(dayRequest.getBreakMinutes());

                    } else {

                        day.setStartTime(null);
                        day.setEndTime(null);
                        day.setEndsNextDay(false);
                        day.setBreakMinutes(0);
                    }

                    return day;
                })
                .toList();

        workScheduleDayRepository.saveAll(updatedDays);

        return savedSchedule.getId();
    }

    @Transactional(readOnly = true)
    public List<WorkScheduleResponse> getAllSchedules(){
return workScheduleRepository.findAll()
        .stream()
        .map(this::toResponse)
        .toList();
    }

    @Transactional(readOnly = true)
    public WorkScheduleResponse getSchedule(Long scheduleId) {

        WorkSchedule schedule =
                workScheduleRepository.findById(scheduleId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Work schedule not found"
                        ));

        return toResponse(schedule);
    }

    private WorkScheduleResponse toResponse(WorkSchedule schedule) {

        WorkScheduleResponse response = new WorkScheduleResponse();
        response.setId(schedule.getId());
        response.setDepartmentId(schedule.getDepartment().getId());
        response.setName(schedule.getName());
        response.setEffectiveFrom(schedule.getEffectiveFrom());
        response.setEffectiveTo(schedule.getEffectiveTo());
        response.setNightOvertimeEnabled(
                schedule.getNightOvertimeEnabled()
        );
        response.setNightOvertimeStartOffsetMinutes(
                schedule.getNightOvertimeStartOffsetMinutes()
        );
        response.setActive(schedule.getActive());
        List<WorkScheduleResponse.DayResponse> dayResponses =
                workScheduleDayRepository
                        .findAllBySchedule_Id(schedule.getId())
                        .stream()
                        .map(day -> {

                            WorkScheduleResponse.DayResponse dayResponse =
                                    new WorkScheduleResponse.DayResponse();

                            dayResponse.setId(day.getId());
                            dayResponse.setIsoWeekday(day.getIsoWeekday());
                            dayResponse.setWorkingDay(day.getWorkingDay());

                            dayResponse.setStartTime(
                                    day.getStartTime() != null
                                            ? day.getStartTime().toString()
                                            : null
                            );

                            dayResponse.setEndTime(
                                    day.getEndTime() != null
                                            ? day.getEndTime().toString()
                                            : null
                            );

                            dayResponse.setEndsNextDay(day.getEndsNextDay());
                            dayResponse.setBreakMinutes(day.getBreakMinutes());

                            dayResponse.setLeaveDayFraction(
                                    day.getLeaveDayFraction()
                            );

                            return dayResponse;
                        })
                        .toList();

        response.setDays(dayResponses);

        return response;
    }
    }





























