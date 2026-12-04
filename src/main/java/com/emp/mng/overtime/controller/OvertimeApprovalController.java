package com.emp.mng.overtime.controller;

import com.emp.mng.overtime.dto.OvertimeApprovalRequest;
import com.emp.mng.overtime.service.OvertimeApprovalService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/overtime-requests")
@RequiredArgsConstructor
public class OvertimeApprovalController {

    private final OvertimeApprovalService overtimeApprovalService;

    @PostMapping("/{requestId}/review")
    public ResponseEntity<ApprovalResponse> approveOrReject(
            @PathVariable Long requestId,
            @RequestBody OvertimeApprovalRequest request) {

        Long approvalId =
                overtimeApprovalService.approveOrReject(
                        requestId,
                        request
                );

        return ResponseEntity.ok(
                new ApprovalResponse(
                        approvalId,
                        "Overtime request reviewed successfully"
                )
        );
    }

    public record ApprovalResponse(
            Long approvalId,
            String message
    ) {}
}