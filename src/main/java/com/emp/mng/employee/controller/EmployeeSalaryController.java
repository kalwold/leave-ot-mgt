package com.emp.mng.employee.controller;

import com.emp.mng.employee.dto.EmployeeSalaryRequest;
import com.emp.mng.employee.dto.EmployeeSalaryResponse;
import com.emp.mng.employee.service.EmployeeSalaryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/employee-salaries")
@RequiredArgsConstructor
public class EmployeeSalaryController {

    private final EmployeeSalaryService employeeSalaryService;

    @PostMapping
    public ResponseEntity<EmployeeSalaryResponse> addSalary(@Valid @RequestBody EmployeeSalaryRequest request){
        return ResponseEntity.status(HttpStatus.CREATED).body(employeeSalaryService.addSalary(request));
    }

    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<List<EmployeeSalaryResponse>> getSalaryHistory(
            @PathVariable Long employeeId) {

        return ResponseEntity.ok(
                employeeSalaryService.getSalaryHistory(employeeId)
        );
    }

    @GetMapping("/employee/{employeeId}/current")
    public ResponseEntity<EmployeeSalaryResponse> getCurrentSalary(
            @PathVariable Long employeeId) {

        return ResponseEntity.ok(
                employeeSalaryService.getCurrentSalary(employeeId)
        );
    }
}
