package com.emp.mng.leave.controller;

import com.emp.mng.leave.service.MonthlyLeaveAccrualService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/leave-accruals")
@RequiredArgsConstructor
public class LeaveAccrualController {

    private final MonthlyLeaveAccrualService monthlyLeaveAccrualService;

    @PostMapping("/process-monthly")
    public ResponseEntity<String> processMonthlyAccruals() {

        monthlyLeaveAccrualService.processMonthlyAccruals();

        return ResponseEntity.ok(
                "Monthly leave accrual processing completed successfully."
        );
    }
}