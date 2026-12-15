package com.emp.mng.leave.service;

import com.emp.mng.leave.dto.LeaveApprovalRequest;
import com.emp.mng.leave.dto.LeaveApprovalResponse;
import com.emp.mng.leave.entity.LeaveApproval;
import com.emp.mng.leave.entity.LeaveRequest;
import com.emp.mng.leave.repository.LeaveApprovalRepository;
import com.emp.mng.leave.repository.LeaveRequestRepository;
import com.emp.mng.schedule.service.LeaveDayCalculator;
import com.emp.mng.user.entity.User;
import com.emp.mng.user.repository.UserRepository;
import com.emp.mng.user.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional
public class LeaveApprovalService {

    private final LeaveApprovalRepository leaveApprovalRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final LeaveDayCalculator leaveDayCalculator;
    private final LeaveUsageService leaveUsageService;

    private User getAuthenticatedUser() {

        String username = SecurityContextHolder.getContext()
                .getAuthentication()
                .getName();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User account not found"
                ));

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User account is not active"
            );
        }

        return user;
    }

    @Transactional
    public LeaveApprovalResponse approveOrReject(
            Long requestId,
            LeaveApprovalRequest request
    ) {

        User currentUser = getAuthenticatedUser();

        List<String> roles = userRoleRepository
                .findAllByUser_Id(currentUser.getId())
                .stream()
                .map(userRole -> userRole.getRole().getRoleCode())
                .toList();

        boolean isAdmin = roles.contains("ADMIN");
        boolean isManager = roles.contains("MANAGER");

        if (!isAdmin && !isManager) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only managers or administrators can review leave requests"
            );
        }

        LeaveRequest leaveRequest =
                leaveRequestRepository.findById(requestId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Leave request not found"
                        ));

        Long departmentId = leaveRequest.getEmployee()
                .getDepartment().getId();

        // Department restriction for managers.
        if (isManager && !isAdmin) {

            if (currentUser.getEmployee() == null
                    || currentUser.getEmployee().getDepartment() == null
                    || leaveRequest.getEmployee().getDepartment() == null) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Manager or employee is not assigned to a department"
                );
            }

            Long managerDepartmentId =
                    currentUser.getEmployee().getDepartment().getId();

            if (!managerDepartmentId.equals(departmentId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only review leave requests from your department"
                );
            }
        }

        if (!"SUBMITTED".equals(leaveRequest.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This leave request has already been reviewed or is not submitted"
            );
        }

        if (request.getDecision() == null
                || request.getDecision().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Decision is required"
            );
        }

        String decision = request.getDecision()
                .trim()
                .toUpperCase(Locale.ROOT);

        String balanceUnit =
                leaveRequest.getLeaveType().getBalanceUnit();

        BigDecimal approvedDays = null;
        BigDecimal approvedCompHours = null;

        LocalDate approvedStartDate = null;
        LocalDate approvedEndDate = null;

        LocalTime approvedStartTime = null;
        LocalTime approvedEndTime = null;

        boolean isDayBased =
                "DAYS".equalsIgnoreCase(balanceUnit)
                        || "NONE".equalsIgnoreCase(balanceUnit);

        boolean isHourBased =
                "HOURS".equalsIgnoreCase(balanceUnit);

        if (!isDayBased && !isHourBased) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported leave balance unit: " + balanceUnit
            );
        }

        switch (decision) {

            // ==========================================
            // FULL APPROVAL
            // ==========================================

            case "APPROVED" -> {

                approvedStartDate =
                        leaveRequest.getRequestedStartDate();

                approvedEndDate =
                        leaveRequest.getRequestedEndDate();

                if (isDayBased) {

                    approvedDays =
                            leaveDayCalculator.calculateWorkingDays(
                                    departmentId,
                                    approvedStartDate,
                                    approvedEndDate
                            );

                    if (leaveRequest.getRequestedDays() == null
                            || approvedDays.compareTo(
                            leaveRequest.getRequestedDays()) != 0) {

                        throw new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Calculated approved days do not match requested days"
                        );
                    }

                }

                else {
                    approvedCompHours = leaveRequest.getRequestedCompHours();

                    if (approvedCompHours == null
                            || approvedCompHours.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Requested compensatory hours are invalid"
                        );
                    }

                    String compensatoryType =
                            leaveRequest.getCompensatoryRequestType();

                    if ("FULL_DAY".equalsIgnoreCase(compensatoryType)) {

                        BigDecimal scheduledHours =
                                leaveDayCalculator.calculateWorkingHours(
                                        departmentId,
                                        approvedStartDate,
                                        approvedEndDate
                                );

                        if (approvedCompHours.compareTo(scheduledHours) != 0) {
                            throw new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST,
                                    "Full-day compensatory hours must equal scheduled working hours"
                            );
                        }

                    } else {

                        approvedStartTime = request.getApprovedStartTime() != null
                                ? request.getApprovedStartTime()
                                : leaveRequest.getRequestedStartTime();

                        approvedEndTime = request.getApprovedEndTime() != null
                                ? request.getApprovedEndTime()
                                : leaveRequest.getRequestedEndTime();

                        if (approvedStartDate.isEqual(approvedEndDate) == false
                                || approvedStartTime == null
                                || approvedEndTime == null
                                || !approvedEndTime.isAfter(approvedStartTime)) {
                            throw new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST,
                                    "A valid approved time interval on one date is required"
                            );
                        }

                        BigDecimal calculatedHours =
                                leaveDayCalculator.calculateCustomWorkingHours(
                                        approvedStartDate,
                                        departmentId,

                                        approvedStartTime,
                                        approvedEndTime
                                );

                        if (approvedCompHours.compareTo(calculatedHours) != 0) {
                            throw new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST,
                                    "Approved compensatory hours must match the approved time interval"
                            );
                        }
                    }
                }
//                else {
//
//                    approvedCompHours =
//                            leaveRequest.getRequestedCompHours();
//
//                    if (approvedCompHours == null
//                            || approvedCompHours.compareTo(
//                            BigDecimal.ZERO) <= 0) {
//
//                        throw new ResponseStatusException(
//                                HttpStatus.BAD_REQUEST,
//                                "Requested compensatory hours are invalid"
//                        );
//                    }
//                }
            }

            // ==========================================
            // PARTIAL APPROVAL
            // ==========================================

            case "PARTIALLY_APPROVED" -> {

                approvedStartDate = request.getApprovedStartDate();
                approvedEndDate = request.getApprovedEndDate();

                if (approvedStartDate == null
                        || approvedEndDate == null) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Approved start and end dates are required"
                    );
                }

                if (approvedEndDate.isBefore(approvedStartDate)
                        || approvedStartDate.isBefore(
                        leaveRequest.getRequestedStartDate())
                        || approvedEndDate.isAfter(
                        leaveRequest.getRequestedEndDate())) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Approved dates must be within the requested leave period"
                    );
                }

                if (isDayBased) {

                    approvedDays =
                            leaveDayCalculator.calculateWorkingDays(
                                    departmentId,
                                    approvedStartDate,
                                    approvedEndDate
                            );

                    if (approvedDays.compareTo(BigDecimal.ZERO) <= 0
                            || approvedDays.compareTo(
                            leaveRequest.getRequestedDays()) >= 0) {

                        throw new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Partial approval must contain fewer working days than requested"
                        );
                    }

                }
                else
                {
                    String compensatoryType =
                            leaveRequest.getCompensatoryRequestType();

                    if ("FULL_DAY".equalsIgnoreCase(compensatoryType)) {

                        BigDecimal scheduledHours =
                                leaveDayCalculator.calculateWorkingHours(
                                        departmentId,
                                        approvedStartDate,
                                        approvedEndDate
                                );

                        if (approvedCompHours.compareTo(scheduledHours) != 0) {
                            throw new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST,
                                    "Full-day approved hours must equal scheduled hours for the approved dates"
                            );
                        }

                    } else {

                        approvedStartTime = request.getApprovedStartTime();
                        approvedEndTime = request.getApprovedEndTime();

                        if (!approvedStartDate.equals(approvedEndDate)
                                || approvedStartTime == null
                                || approvedEndTime == null
                                || !approvedEndTime.isAfter(approvedStartTime)) {
                            throw new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST,
                                    "Valid approved start and end times are required"
                            );
                        }

                        BigDecimal calculatedHours =
                                leaveDayCalculator.calculateCustomWorkingHours(

                                        approvedStartDate,
                                        departmentId,
                                        approvedStartTime,
                                        approvedEndTime
                                );

                        if (approvedCompHours.compareTo(calculatedHours) != 0) {
                            throw new ResponseStatusException(
                                    HttpStatus.BAD_REQUEST,
                                    "Approved compensatory hours must match the approved time interval"
                            );
                        }
                    }
//                    approvedCompHours =
//                            request.getApprovedCompHours();
//
//                    if (approvedCompHours == null
//                            || approvedCompHours.compareTo(
//                            BigDecimal.ZERO) <= 0
//                            || approvedCompHours.compareTo(
//                            leaveRequest.getRequestedCompHours()) >= 0) {
//
//                        throw new ResponseStatusException(
//                                HttpStatus.BAD_REQUEST,
//                                "Partial approval hours must be positive and less than requested hours"
//                        );
//                    }
//
//                    // Ensure approved hours do not exceed
//                    // scheduled working hours in the approved period.
//                    BigDecimal scheduledHours =
//                            leaveDayCalculator.calculateWorkingHours(
//                                    departmentId,
//                                    approvedStartDate,
//                                    approvedEndDate
//                            );
//
//                    if (approvedCompHours.compareTo(scheduledHours) > 0) {
//                        throw new ResponseStatusException(
//                                HttpStatus.BAD_REQUEST,
//                                "Approved hours exceed scheduled working hours"
//                        );
//                    }
                }
            }

            // ==========================================
            // REJECTION
            // ==========================================

            case "REJECTED" -> {
                // No deduction or approved quantities.
            }

            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Decision must be APPROVED, PARTIALLY_APPROVED, or REJECTED"
            );
        }

        // ==========================================
        // DEDUCT BALANCE FOR DAYS OR HOURS
        // ==========================================

        if ("APPROVED".equals(decision)
                || "PARTIALLY_APPROVED".equals(decision)) {

            if ("DAYS".equalsIgnoreCase(balanceUnit)) {

                leaveUsageService.deductLeaveBalance(
                        leaveRequest,
                        approvedDays,
                        approvedStartDate,
                        currentUser
                );

            } else if ("HOURS".equalsIgnoreCase(balanceUnit)) {

                leaveUsageService.deductLeaveBalance(
                        leaveRequest,
                        approvedCompHours,
                        approvedStartDate,
                        currentUser
                );

            }

            // NONE (Unpaid Leave) does not deduct a balance.
        }

        // ==========================================
        // SAVE APPROVAL HISTORY
        // ==========================================

        LeaveApproval approval = new LeaveApproval();

        approval.setLeaveRequest(leaveRequest);
        approval.setApprover(currentUser);
        approval.setApprovalStep(1);
        approval.setDecision(decision);

        approval.setApprovedDays(approvedDays);
        approval.setApprovedCompHours(approvedCompHours);

        approval.setComments(request.getComments());

        leaveApprovalRepository.save(approval);

        // ==========================================
        // UPDATE LEAVE REQUEST
        // ==========================================

        leaveRequest.setStatus(decision);

        if ("APPROVED".equals(decision)
                || "PARTIALLY_APPROVED".equals(decision)) {

            leaveRequest.setApprovedStartDate(approvedStartDate);
            leaveRequest.setApprovedEndDate(approvedEndDate);
            leaveRequest.setApprovedDays(approvedDays);
            leaveRequest.setApprovedCompHours(approvedCompHours);
            leaveRequest.setApprovedStartTime(approvedStartTime);
            leaveRequest.setApprovedEndTime(approvedEndTime);
//            leaveRequest.setApprovedStartTime(
//                    leaveRequest.getRequestedStartTime()
//            );
//
//            leaveRequest.setApprovedEndTime(
//                    leaveRequest.getRequestedEndTime()
//            );

        } else {

            leaveRequest.setApprovedStartDate(null);
            leaveRequest.setApprovedEndDate(null);
            leaveRequest.setApprovedDays(null);
            leaveRequest.setApprovedCompHours(null);
            leaveRequest.setApprovedStartTime(null);
            leaveRequest.setApprovedEndTime(null);
        }

        leaveRequestRepository.save(leaveRequest);

        // ==========================================
        // BUILD RESPONSE
        // ==========================================

        LeaveApprovalResponse response =
                new LeaveApprovalResponse();

        response.setId(approval.getId());
        response.setLeaveRequestId(leaveRequest.getId());
        response.setApproverUserId(currentUser.getId());
        response.setApproverUsername(currentUser.getUsername());
        response.setApprovalStep(approval.getApprovalStep());
        response.setDecision(approval.getDecision());

        response.setApprovedStartDate(approvedStartDate);
        response.setApprovedEndDate(approvedEndDate);
        response.setApprovedDays(approvedDays);
        response.setApprovedCompHours(approvedCompHours);

        response.setComments(approval.getComments());
        response.setDecidedAt(approval.getDecidedAt());

        return response;
    }

//    public LeaveApprovalResponse approveOrReject(Long requestId, LeaveApprovalRequest request) {
//        User currentUser = getAuthenticatedUser();
//        List<String> roles = userRoleRepository.findAllByUser_Id(currentUser.getId())
//                .stream()
//                .map(userRole -> userRole.getRole().getRoleCode())
//                .toList();
//        boolean isAdmin = roles.contains("ADMIN");
//        boolean isManager = roles.contains("MANAGER");
//        if (!isAdmin && !isManager) {
//            throw new ResponseStatusException(
//                    HttpStatus.FORBIDDEN,
//                    "Only managers or administrators can review leave requests"
//            );
//        }
//        LeaveRequest leaveRequest = leaveRequestRepository.findById(requestId)
//                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave Request Not Found"));
//
//        Long departmentId = leaveRequest.getEmployee()
//                .getDepartment().getId();
//
//        // Managers can only review requests within their own department.
//        if (isManager && !isAdmin) {
//            Long managerDepartmentId = currentUser.getEmployee().getDepartment().getId();
//            Long requestDepartmentId = leaveRequest.getEmployee().getDepartment().getId();
//            if (!managerDepartmentId.equals(requestDepartmentId)) {
//                throw new ResponseStatusException(
//                        HttpStatus.FORBIDDEN,
//                        "You can only review leave requests from your department"
//                );
//            }
//        }
//        // Only submitted requests can be reviewed.
//        if (!"SUBMITTED".equals(leaveRequest.getStatus())) {
//            throw new ResponseStatusException(HttpStatus.CONFLICT,
//                    "This leave request has already been reviewed or is not submitted"
//            );
//        }
//        if (request.getDecision() == null
//                || request.getDecision().isBlank()) {
//            throw new ResponseStatusException(
//                    HttpStatus.BAD_REQUEST,
//                    "Decision is required"
//            );
//        }
//        String decision = request.getDecision()
//                .trim()
//                .toUpperCase(Locale.ROOT);
//
//        BigDecimal approvedDays = null;
//        LocalDate approvedStartDate = null;
//        LocalDate approvedEndDate = null;
//
//        switch (decision) {
//            case "APPROVED" -> {
//                approvedStartDate = leaveRequest.getRequestedStartDate();
//                approvedEndDate = leaveRequest.getRequestedEndDate();
//                approvedDays = leaveDayCalculator.calculateWorkingDays(
//                        departmentId,
//                        approvedStartDate,
//                        approvedEndDate
//                );
//
//                if (approvedDays.compareTo(leaveRequest.getRequestedDays()) != 0) {
//                    throw new ResponseStatusException(
//                            HttpStatus.BAD_REQUEST,
//                            "Calculated approved days do not match requested days"
//                    );
//                }
//            }
//            case "PARTIALLY_APPROVED" -> {
//                approvedStartDate = request.getApprovedStartDate();
//                approvedEndDate = request.getApprovedEndDate();
//                if (approvedStartDate == null || approvedEndDate == null) {
//                    throw new ResponseStatusException(
//                            HttpStatus.BAD_REQUEST,
//                            "Approved start date and end date are required for partial approval"
//                    );
//                }
//                if (approvedEndDate.isBefore(approvedStartDate)) {
//                    throw new ResponseStatusException(
//                            HttpStatus.BAD_REQUEST,
//                            "Approved end date cannot be before approved start date"
//                    );
//                }
//                if (approvedStartDate.isBefore(
//
//                leaveRequest.getRequestedStartDate())
//                        || approvedEndDate.isAfter(
//                        leaveRequest.getRequestedEndDate())) {
//                    throw new ResponseStatusException(
//                            HttpStatus.BAD_REQUEST,
//                            "Approved dates must be within the requested leave period"
//                    );
//                }
//                approvedDays = leaveDayCalculator.calculateWorkingDays(
//                        departmentId,
//                        approvedStartDate,
//                        approvedEndDate
//                );
//
//                if (approvedDays.compareTo(BigDecimal.ZERO) <= 0
//                        || approvedDays.compareTo(
//                        leaveRequest.getRequestedDays()) >= 0) {
//
//                    throw new ResponseStatusException(
//                            HttpStatus.BAD_REQUEST,
//                            "Partial approval must contain at least one working day and fewer days than requested"
//                    );
//                }
//            }
//
//            case "REJECTED" ->{
//            // No approved dates or days for rejected requests.
//        }
//
//            default -> throw new ResponseStatusException(
//                    HttpStatus.BAD_REQUEST,
//                    "Decision must be APPROVED, PARTIALLY_APPROVED, or REJECTED"
//            );
//        }
//// Create the approval history record.
//        LeaveApproval approval = new LeaveApproval();
//
//        if ("APPROVED".equals(decision)
//                || "PARTIALLY_APPROVED".equals(decision)) {
//
//            leaveUsageService.deductAnnualLeave(
//                    leaveRequest,
//                    approvedDays,
//                    approvedStartDate,
//                    currentUser
//            );
//        }
//        approval.setLeaveRequest(leaveRequest);
//        approval.setApprover(currentUser);
//        approval.setApprovalStep(1);
//        approval.setDecision(decision);
//        approval.setApprovedDays(approvedDays);
//        approval.setComments(request.getComments());
//
//        leaveApprovalRepository.save(approval);
//
//        // Update the leave request itself.
//        leaveRequest.setStatus(decision);
//
//
//        if ("APPROVED".equals(decision)
//                || "PARTIALLY_APPROVED".equals(decision)) {
//            leaveRequest.setApprovedStartDate(approvedStartDate);
//
//            leaveRequest.setApprovedEndDate(approvedEndDate);
//
//            leaveRequest.setApprovedDays(approvedDays);
//
//        } else {
//
//            leaveRequest.setApprovedStartDate(null);
//            leaveRequest.setApprovedEndDate(null);
//            leaveRequest.setApprovedDays(null);
//        }
//
//        leaveRequestRepository.save(leaveRequest);
//        LeaveApprovalResponse response = new LeaveApprovalResponse();
//
//        response.setId(approval.getId());
//        response.setLeaveRequestId(leaveRequest.getId());
//        response.setApproverUserId(currentUser.getId());
//        response.setApproverUsername(currentUser.getUsername());
//        response.setApprovalStep(approval.getApprovalStep());
//        response.setDecision(approval.getDecision());
//        response.setApprovedStartDate(leaveRequest.getApprovedStartDate());
//        response.setApprovedEndDate(leaveRequest.getApprovedEndDate());
//        response.setApprovedDays(approval.getApprovedDays());
//        response.setComments(approval.getComments());
//        response.setDecidedAt(approval.getDecidedAt());
//
//        return response;
//    }
}
