package com.emp.mng.employee.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class EmployeeSalaryRequest {

    @NotNull
    private Long employeeId;

    @NotNull
    @DecimalMin(value = "0.01")
    private BigDecimal basicSalary;

    @NotNull
    private LocalDate effectiveFrom;

    @Size(max = 1000)
    private String reason;
}
