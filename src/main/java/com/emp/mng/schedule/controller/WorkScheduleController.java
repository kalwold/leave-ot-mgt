package com.emp.mng.schedule.controller;

import com.emp.mng.schedule.dto.WorkScheduleRequest;
import com.emp.mng.schedule.dto.WorkScheduleResponse;
import com.emp.mng.schedule.service.WorkScheduleService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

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

    @PutMapping("/{scheduleId}")
    public ResponseEntity<Long> updateSchedule(
            @PathVariable Long scheduleId,
            @Valid @RequestBody WorkScheduleRequest request
    ) {
        Long updatedId = workScheduleService.updateSchedule(scheduleId, request);
        return ResponseEntity.ok(updatedId);
    }

    @GetMapping
    public ResponseEntity<List<WorkScheduleResponse>> getAllSchedules() {

        return ResponseEntity.ok(
                workScheduleService.getAllSchedules()
        );
    }

    @GetMapping("/{scheduleId}")
    public ResponseEntity<WorkScheduleResponse> getSchedule(
            @PathVariable Long scheduleId) {

        return ResponseEntity.ok(
                workScheduleService.getSchedule(scheduleId)
        );
    }
}