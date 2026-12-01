package com.emp.mng.leave.controller;

import com.emp.mng.leave.dto.LeaveAllocationRequest;
import com.emp.mng.leave.dto.LeaveAllocationResponse;
import com.emp.mng.leave.service.LeaveAllocationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/leave-allocations")
@RequiredArgsConstructor
public class LeaveAllocationController {

    private final LeaveAllocationService leaveAllocationService;

    @PostMapping
    public LeaveAllocationResponse allocateLeave(
            @RequestBody LeaveAllocationRequest request
    ) {
        return leaveAllocationService.allocateLeave(request);
    }
}