package com.emp.mng.leave.controller;

import com.emp.mng.leave.dto.LeaveBalanceResponse;
import com.emp.mng.leave.service.LeaveBalanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/leave-balances")
@RequiredArgsConstructor
public class LeaveBalanceController {

    private final LeaveBalanceService leaveBalanceService;

    @GetMapping("/{employeeId}/{leaveTypeId}")
    public LeaveBalanceResponse getBalance(
            @PathVariable Long employeeId,
            @PathVariable Long leaveTypeId
    ) {
        return leaveBalanceService.calculateBalance(
                employeeId, leaveTypeId);
    }
}