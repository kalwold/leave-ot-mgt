
package com.emp.mng.schedule.controller;

import com.emp.mng.schedule.dto.HolidayCreateRequest;
import com.emp.mng.schedule.dto.HolidayResponse;
import com.emp.mng.schedule.service.HolidayService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/holidays")
@RequiredArgsConstructor
public class HolidayController {

    private final HolidayService holidayService;

    @PostMapping
    public ResponseEntity<HolidayResponse> createHoliday(
            @RequestBody HolidayCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(holidayService.createHoliday(request));
    }

    @GetMapping
    public ResponseEntity<List<HolidayResponse>> getAllHolidays() {
        return ResponseEntity.ok(holidayService.getAllHolidays());
    }

    @PutMapping("/{holidayId}")
    public ResponseEntity<HolidayResponse> updateHoliday(
            @PathVariable Long holidayId,
            @RequestBody HolidayCreateRequest request
    ) {
        return ResponseEntity.ok(
                holidayService.updateHoliday(holidayId, request)
        );
    }

    @DeleteMapping("/{holidayId}")
    public ResponseEntity<Void> deleteHoliday(
            @PathVariable Long holidayId
    ) {
        holidayService.deleteHoliday(holidayId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/range")
    public ResponseEntity<List<HolidayResponse>> getHolidaysByDateRange(
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate,
            @RequestParam(required = false) Long departmentId
    ) {
        return ResponseEntity.ok(
                holidayService.getHolidaysByDateRange(startDate, endDate, departmentId)
        );
    }
}
