package com.emp.mng.overtime.controller;

import com.emp.mng.overtime.dto.OvertimeRequestCreateRequest;
import com.emp.mng.overtime.dto.OvertimeRequestResponse;
import com.emp.mng.overtime.service.OvertimeRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/overtime-requests")
public class OvertimeRequestController {

    private final OvertimeRequestService overtimeRequestService;

    @PostMapping
    public ResponseEntity<OvertimeRequestResponse> createRequest(@RequestBody OvertimeRequestCreateRequest request){
        OvertimeRequestResponse response = overtimeRequestService.createRequest(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<OvertimeRequestResponse>> getAllOvertimeRequests(){
        return ResponseEntity.ok().body(overtimeRequestService.getAllOvertimeRequests());
    }

    @GetMapping("/{employeeId}")
    public ResponseEntity<List<OvertimeRequestResponse>> getEmployeesAllOvertimeRequests(@PathVariable Long employeeId){
        return ResponseEntity.ok().body(overtimeRequestService.getAllEmployeesOvertimeRequests(employeeId));
    }
}
