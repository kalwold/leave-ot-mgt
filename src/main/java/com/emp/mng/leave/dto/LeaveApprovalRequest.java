package com.emp.mng.leave.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class LeaveApprovalRequest {

    @NotBlank(message = "Decision is required")
    private String decision;

    private LocalDate approvedStartDate;

    private LocalDate approvedEndDate;

    @Positive(message = "Approved days must be greater than zero")
    private BigDecimal approvedDays;

    private String comments;

    @Positive(message = "Approved compensatory hours must be greater than zero")
    private BigDecimal approvedCompHours;
}
