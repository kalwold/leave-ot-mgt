package com.emp.mng.leave.controller;

import com.emp.mng.leave.dto.LeaveApprovalRequest;
import com.emp.mng.leave.dto.LeaveApprovalResponse;
import com.emp.mng.leave.entity.LeaveApproval;
import com.emp.mng.leave.service.LeaveApprovalService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/leave-requests")
@RequiredArgsConstructor
public class LeaveApprovalController {

    private final LeaveApprovalService leaveApprovalService;

    @PostMapping("/{requestId}/approval")
    public LeaveApprovalResponse approveOrReject(
            @PathVariable Long requestId,
            @RequestBody LeaveApprovalRequest request
    ) {
        return leaveApprovalService.approveOrReject(requestId, request);
    }
}