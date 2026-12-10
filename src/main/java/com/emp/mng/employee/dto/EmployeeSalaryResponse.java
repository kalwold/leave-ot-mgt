package com.emp.mng.employee.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@Setter
public class EmployeeSalaryResponse {

    private Long id;

    private Long employeeId;

    private String employeeNo;

    private String employeeName;

    private BigDecimal basicSalary;

    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    private String reason;

    private String createdByUsername;

    private OffsetDateTime createdAt;
}