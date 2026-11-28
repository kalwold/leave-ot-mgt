package com.emp.mng.leave.service;

import com.emp.mng.leave.dto.LeaveRequestResponse;
import com.emp.mng.leave.entity.LeaveRequest;
import org.springframework.stereotype.Component;

@Component
public class LeaveRequestMapper {

    public LeaveRequestResponse toResponse(LeaveRequest leaveRequest) {

        LeaveRequestResponse response = new LeaveRequestResponse();

        response.setId(leaveRequest.getId());

        response.setEmployeeId(leaveRequest.getEmployee().getId());
        response.setEmployeeNo(leaveRequest.getEmployee().getEmployeeNo());
        response.setEmployeeName(leaveRequest.getEmployee().getFullName());
        if (leaveRequest.getSubmittedBy() != null) {
            response.setSubmittedByUserId(leaveRequest.getSubmittedBy().getId());

            response.setSubmittedByUsername(leaveRequest.getSubmittedBy().getUsername());
            if (leaveRequest.getSubmittedBy().getEmployee() != null) {
            response.setSubmittedByEmployeeName(leaveRequest.getSubmittedBy().getEmployee().getFullName());
        }}
        response.setLeaveTypeId(leaveRequest.getLeaveType().getId());
        response.setLeaveTypeCode(leaveRequest.getLeaveType().getCode());
        response.setLeaveTypeName(leaveRequest.getLeaveType().getName());

        response.setPolicyId(leaveRequest.getPolicy().getId());

        response.setRequestedStartDate(leaveRequest.getRequestedStartDate());
        response.setRequestedEndDate(leaveRequest.getRequestedEndDate());
        response.setRequestedDays(leaveRequest.getRequestedDays());

        response.setVerifiedStartDate(leaveRequest.getVerifiedStartDate());
        response.setVerifiedEndDate(leaveRequest.getVerifiedEndDate());

        response.setApprovedStartDate(leaveRequest.getApprovedStartDate());
        response.setApprovedEndDate(leaveRequest.getApprovedEndDate());
        response.setApprovedDays(leaveRequest.getApprovedDays());

        response.setRequestedCompHours(leaveRequest.getRequestedCompHours());
        response.setApprovedCompHours(leaveRequest.getApprovedCompHours());

        response.setReason(leaveRequest.getReason());
        response.setStatus(leaveRequest.getStatus());

        response.setSubmittedAt(leaveRequest.getSubmittedAt());
        response.setCompletedAt(leaveRequest.getCompletedAt());
        response.setCreatedAt(leaveRequest.getCreatedAt());
        response.setUpdatedAt(leaveRequest.getUpdatedAt());

        return response;
    }
}