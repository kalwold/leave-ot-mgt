package com.emp.mng.attendance.controller;

import com.emp.mng.attendance.dto.AttendanceCreateRequest;
import com.emp.mng.attendance.dto.AttendanceResponse;
import com.emp.mng.attendance.dto.AttendanceUpdateRequest;
import com.emp.mng.attendance.service.AttendanceRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/attendance")
@RequiredArgsConstructor
public class AttendanceRecordController {

    private final AttendanceRecordService attendanceRecordService;

    @PostMapping
    public ResponseEntity<AttendanceResponse> createAttendance(
            @RequestBody AttendanceCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(attendanceRecordService.createAttendance(request));
    }

    @PutMapping("/{attendanceId}")
    public ResponseEntity<AttendanceResponse> updateAttendance(
            @PathVariable Long attendanceId,
            @RequestBody AttendanceUpdateRequest request
    ) {
        return ResponseEntity.ok(
                attendanceRecordService.updateAttendance(attendanceId, request)
        );
    }

    @GetMapping("/{attendanceId}")
    public ResponseEntity<AttendanceResponse> getAttendanceById(
            @PathVariable Long attendanceId
    ) {
        return ResponseEntity.ok(
                attendanceRecordService.getAttendanceById(attendanceId)
        );
    }

    @GetMapping("/my-attendance")
    public ResponseEntity<List<AttendanceResponse>> getMyAttendance() {
        return ResponseEntity.ok(
                attendanceRecordService.getMyAttendance()
        );
    }

    @GetMapping("/department")
    public ResponseEntity<List<AttendanceResponse>> getDepartmentAttendance(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate
    ) {
        return ResponseEntity.ok(
                attendanceRecordService.getDepartmentAttendance(startDate, endDate)
        );
    }
}