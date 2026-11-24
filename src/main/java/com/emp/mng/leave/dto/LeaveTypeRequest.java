package com.emp.mng.leave.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class LeaveTypeRequest {
    @NotBlank(message = "Leave type code is required")
    @Size(max = 30, message = "Code cannot exceed 30 characters")
    private String code;

    @NotBlank(message = "Leave type name is required")
    @Size(max = 100, message = "Name cannot exceed 100 characters")
    private String name;

    @NotBlank(message = "Balance unit is required")
    @Pattern(
            regexp = "DAYS|HOURS|NONE",
            message = "Balance unit must be DAYS, HOURS, or NONE"
    )
    private String balanceUnit;

    @NotNull(message = "Paid status is required")
    private Boolean paid;

    @NotNull(message = "Half-day setting is required")
    private Boolean allowHalfDay;
}
