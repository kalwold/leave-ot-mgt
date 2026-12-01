package com.emp.mng.leave.controller;

import com.emp.mng.leave.dto.LeaveRequestRequest;
import com.emp.mng.leave.dto.LeaveRequestResponse;
import com.emp.mng.leave.service.LeaveRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/leave-requests")
@RequiredArgsConstructor
public class LeaveRequestController {

    private final LeaveRequestService leaveRequestService;

    @PostMapping
    public ResponseEntity<LeaveRequestResponse> createRequest(
            @Valid @RequestBody LeaveRequestRequest request) {
LeaveRequestResponse response = leaveRequestService.createRequest(request);
return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<LeaveRequestResponse> getRequestById(
            @PathVariable Long id) {

        LeaveRequestResponse response =
                leaveRequestService.getRequestById(id);

        return ResponseEntity.ok(response);
    }
    @GetMapping("/my-requests")
    public ResponseEntity<List<LeaveRequestResponse>> getMyRequests() {

        List<LeaveRequestResponse> requests =
                leaveRequestService.getMyRequests();

        return ResponseEntity.ok(requests);
    }

    @GetMapping("/department-requests")
    public ResponseEntity<List<LeaveRequestResponse>> getDepartmentRequests() {

        List<LeaveRequestResponse> requests =
                leaveRequestService.getDepartmentRequests();

        return ResponseEntity.ok(requests);
    }
    @PatchMapping("/{id}/cancel")
    public ResponseEntity<LeaveRequestResponse> cancelRequest(
            @PathVariable Long id) {

        LeaveRequestResponse response =
                leaveRequestService.cancelRequest(id);

        return ResponseEntity.ok(response);
    }
 }
