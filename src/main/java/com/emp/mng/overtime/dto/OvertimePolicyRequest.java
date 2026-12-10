package com.emp.mng.overtime.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class OvertimePolicyRequest {
    @NotNull
    private Long overtimeCategoryId;

    @NotNull
    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    @NotNull
    private Boolean allowFixedRate;

    @NotNull
    private Boolean allowSalaryBased;

    @DecimalMin(value = "0.01")
    private BigDecimal fixedHourlyRate;

    @NotBlank
    private String salaryComponent;

    @DecimalMin(value = "0.01")
    private BigDecimal monthlyHoursDivisor;

    @NotNull
    @DecimalMin(value = "0.01")
    private BigDecimal paymentMultiplier;

    @NotNull
    @DecimalMin(value = "0.01")
    private BigDecimal compensatoryMultiplier;

    @NotNull
    private Boolean allowCompensatory;

    @NotNull
    @Min(1)
    private Integer priority;
}
