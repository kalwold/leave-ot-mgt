package com.emp.mng.leave.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
public class LeaveRequestRequest {
    @NotNull(message = "Leave type ID is required")
    private Long leaveTypeId;

    @NotNull(message = "Employee ID is required")
    private Long employeeId;

    @NotNull(message = "Start date is required")
    private LocalDate requestedStartDate;

    @NotNull(message = "End date is required")
    private LocalDate requestedEndDate;

    @Size(max = 2000, message = "Reason cannot exceed 2000 characters")
    private String reason;

    // Used only when requesting Compensatory Leave.
// FULL_DAY, HALF_DAY or CUSTOM_HOURS.
    private String compensatoryRequestType;
    private LocalTime requestedStartTime;
    private LocalTime requestedEndTime;

    @DecimalMin(value = "0.01",
            message = "Requested compensatory hours must be greater than zero")
    private BigDecimal requestedCompHours;
}
