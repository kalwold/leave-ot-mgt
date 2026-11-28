package com.emp.mng.leave.controller;

import com.emp.mng.leave.dto.LeaveRequestRequest;
import com.emp.mng.leave.dto.LeaveRequestResponse;
import com.emp.mng.leave.service.LeaveRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
 }
