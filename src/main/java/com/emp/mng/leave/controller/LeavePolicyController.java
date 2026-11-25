
package com.emp.mng.leave.controller;

import com.emp.mng.leave.dto.LeavePolicyRequest;
import com.emp.mng.leave.dto.LeavePolicyResponse;
import com.emp.mng.leave.service.LeavePolicyService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/leave-policies")
@RequiredArgsConstructor
public class LeavePolicyController {

    private final LeavePolicyService leavePolicyService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LeavePolicyResponse createLeavePolicy(
            @Valid @RequestBody LeavePolicyRequest request) {

        return leavePolicyService.createLeavePolicy(request);
    }

    @GetMapping
    public List<LeavePolicyResponse> getAllLeavePolicies() {
        return leavePolicyService.getAllLeavePolicies();
    }

    @GetMapping("/active")
    public List<LeavePolicyResponse> getActiveLeavePolicies() {
        return leavePolicyService.getActiveLeavePolicies();
    }

    @GetMapping("/{id}")
    public LeavePolicyResponse getLeavePolicyById(@PathVariable Long id) {
        return leavePolicyService.getLeavePolicyById(id);
    }

    @GetMapping("/leave-type/{leaveTypeId}")
    public List<LeavePolicyResponse> getLeavePoliciesByLeaveType(
            @PathVariable Long leaveTypeId) {

        return leavePolicyService.getLeavePoliciesByLeaveType(leaveTypeId);
    }

    @GetMapping("/leave-type/{leaveTypeId}/active")
    public LeavePolicyResponse getActivePolicyByLeaveType(
            @PathVariable Long leaveTypeId) {

        return leavePolicyService.getActivePolicyByLeaveType(leaveTypeId);
    }

    @PutMapping("/{id}")
    public LeavePolicyResponse updateLeavePolicy(
            @PathVariable Long id,
            @Valid @RequestBody LeavePolicyRequest request) {

        return leavePolicyService.updateLeavePolicy(id, request);
    }

    @PatchMapping("/{id}/status")
    public LeavePolicyResponse updateLeavePolicyStatus(
            @PathVariable Long id,
            @RequestParam boolean active) {

        return leavePolicyService.updateLeavePolicyStatus(id, active);
    }
}
