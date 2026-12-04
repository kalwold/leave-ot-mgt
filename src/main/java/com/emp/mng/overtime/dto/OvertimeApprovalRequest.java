package com.emp.mng.overtime.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
public class OvertimeApprovalRequest {
    private String decision;
    private OffsetDateTime verifiedStartAt;
    private OffsetDateTime verifiedEndAt;
    private String compensationMethod;
    private String calculationMethod;
    private String comments;
}
