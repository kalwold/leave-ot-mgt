package com.emp.mng.leave.controller;

import com.emp.mng.leave.dto.LeaveTypeRequest;
import com.emp.mng.leave.dto.LeaveTypeResponse;
import com.emp.mng.leave.service.LeaveTypeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/leave-types")
@RequiredArgsConstructor
public class LeaveTypeController {
    private final LeaveTypeService leaveTypeService;

    @PostMapping
    public ResponseEntity<LeaveTypeResponse> createLeaveType(
            @Valid @RequestBody LeaveTypeRequest request
            ){
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(leaveTypeService.createLeaveType(request));
    }

    @GetMapping
    public ResponseEntity<List<LeaveTypeResponse>> getAllLeaveTypes()
    {
        return ResponseEntity.ok(leaveTypeService.getAllLeaveTypes());
    }
    @GetMapping("/active")
    public ResponseEntity<List<LeaveTypeResponse>> getActiveLeaveTypes (){
        return ResponseEntity.ok(leaveTypeService.getActiveLeaveTypes());

    }

    @GetMapping("/{id}")
    public ResponseEntity<LeaveTypeResponse> getLeaveTypeById(@Valid @PathVariable Long  id){
        return ResponseEntity.ok(leaveTypeService.getLeaveTypeById(id));
    }



 }
