package com.emp.mng.schedule.controller;

import com.emp.mng.schedule.dto.WorkScheduleRequest;
import com.emp.mng.schedule.service.WorkScheduleService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/work-schedules")
@RequiredArgsConstructor
public class WorkScheduleController {

    private final WorkScheduleService workScheduleService;

    @PostMapping
    public ResponseEntity<Long> createSchedule(
            @Valid @RequestBody WorkScheduleRequest request) {

        Long scheduleId = workScheduleService.createSchedule(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(scheduleId);
    }
}