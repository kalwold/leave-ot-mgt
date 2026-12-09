package com.emp.mng.overtime.controller;

import com.emp.mng.overtime.dto.OvertimeRequestCreateRequest;
import com.emp.mng.overtime.dto.OvertimeRequestResponse;
import com.emp.mng.overtime.service.OvertimeRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
