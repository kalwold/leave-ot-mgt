package com.emp.mng.leave.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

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
}
