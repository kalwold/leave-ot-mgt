package com.emp.mng.leave.service;

import com.emp.mng.employee.entity.Employee;
import com.emp.mng.employee.repository.EmployeeRepository;
import com.emp.mng.leave.dto.LeavePolicyRequest;
import com.emp.mng.leave.dto.LeaveRequestRequest;
import com.emp.mng.leave.dto.LeaveRequestResponse;
import com.emp.mng.leave.entity.LeavePolicy;
import com.emp.mng.leave.entity.LeaveRequest;
import com.emp.mng.leave.entity.LeaveType;
import com.emp.mng.leave.repository.LeavePolicyRepository;
import com.emp.mng.leave.repository.LeaveRequestRepository;
import com.emp.mng.leave.repository.LeaveTypeRepository;
import com.emp.mng.schedule.service.LeaveDayCalculator;
import com.emp.mng.user.entity.User;
import com.emp.mng.user.repository.UserRepository;
import com.emp.mng.user.repository.UserRoleRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class LeaveRequestService {
    private final LeaveRequestRepository leaveRequestRepository;
    private final LeavePolicyRepository leavePolicyRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final LeaveRequestMapper leaveRequestMapper;
    private final LeaveDayCalculator leaveDayCalculator;
    private final UserRoleRepository userRoleRepository;
    private final EntityManager entityManager;

    private User getAuthenticatedUser(){
        String username = SecurityContextHolder.getContext()
                .getAuthentication()
                .getName();
        User user = userRepository.findByUsername(username)
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND, "User Account Not Found"));


        if(!Boolean.TRUE.equals(user.getActive())){
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User Account is not Active");
        }
        return user;

    }

    public LeaveRequestResponse createRequest(LeaveRequestRequest request){

        // get authenticated User
        User submitter = getAuthenticatedUser();

        if(request.getRequestedEndDate().isBefore(request.getRequestedStartDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End Date Can not be Before Start Date");
        }
        //Retrieve the employee whose leave is being requested
        Employee employee = employeeRepository.findById(request.getEmployeeId()).orElseThrow(
                ()-> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee Not Found")
        );

        if (employee.getDepartment() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The employee is not assigned to a department"
            );
        }
         // Retrieve the leave type
        LeaveType leaveType = leaveTypeRepository.findById(
                request.getLeaveTypeId()
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Leave type not found"
        ));

        if (!Boolean.TRUE.equals(leaveType.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This leave type is inactive and cannot be requested"
            );
        }
        //Find applicable leave policy
        LeavePolicy policy = leavePolicyRepository.findApplicablePolicy(
                leaveType.getId(),
                request.getRequestedStartDate(),
                request.getRequestedEndDate())
                .orElseThrow(
                        ()->new ResponseStatusException(HttpStatus.BAD_REQUEST, "No applicable leave policy found for the requested dates")
                );
        //Create the leave request object
        LeaveRequest leaveRequest = new LeaveRequest();

        leaveRequest.setEmployee(employee);
        leaveRequest.setSubmittedBy(submitter);
        leaveRequest.setLeaveType(leaveType);
        leaveRequest.setPolicy(policy);
        leaveRequest.setRequestedStartDate(request.getRequestedStartDate());
        leaveRequest.setRequestedEndDate(request.getRequestedEndDate());
        leaveRequest.setReason(request.getReason());
//if (!submitter.getEmployee().getDepartment().getId().equals(employee.getDepartment().getId())){
//    throw new ResponseStatusException(
//            HttpStatus.FORBIDDEN, "You can only submit leave requests for employees in your department"
//    );}

        // Retrieve the authenticated user's roles
        List<String> roles = userRoleRepository
                .findAllByUser_Id(submitter.getId())
                .stream()
                .map(userRole -> userRole.getRole().getRoleCode())
                .toList();

// Check the user's permissions
        boolean isAdmin = roles.contains("ADMIN");
        boolean isManager = roles.contains("MANAGER");
        boolean isEmployee = roles.contains("EMPLOYEE");

// Only these roles can submit leave requests
        if (!isAdmin && !isManager && !isEmployee) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to submit leave requests"
            );
        }

// Admin can submit for employees in any department.
// Manager and Employee are restricted to their own department.
        if (!isAdmin) {

            if (submitter.getEmployee() == null
                    || submitter.getEmployee().getDepartment() == null
                    || !submitter.getEmployee().getDepartment().getId()
                    .equals(employee.getDepartment().getId())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only submit leave requests for employees in your department"
                );
            }
        }
    if (!"ACTIVE".equalsIgnoreCase(employee.getEmploymentStatus())){
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Leave requests can only be submitted for active employees"
        );
    }

        // 8. Calculate actual working days
        BigDecimal requestedDays = leaveDayCalculator.calculateWorkingDays(
                employee.getDepartment().getId(),
                request.getRequestedStartDate(),
                request.getRequestedEndDate()
        );

// Reject requests containing no working days
        if (requestedDays.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The requested date range contains no working days"
            );
        }

        List<String> blockingStatuses = List.of(
                "SUBMITTED",
                "PENDING",
                "APPROVED",
                "PARTIALLY_APPROVED"
        );

        boolean hasOverlap =
                leaveRequestRepository
                        .existsByEmployee_IdAndStatusInAndRequestedStartDateLessThanEqualAndRequestedEndDateGreaterThanEqual(
                                employee.getId(),
                                blockingStatuses,
                                request.getRequestedEndDate(),
                                request.getRequestedStartDate()
                        );

        if (hasOverlap) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The employee already has a leave request overlapping these dates"
            );
        }
// 9. Set calculated days
        leaveRequest.setRequestedDays(requestedDays);

// 10. Set initial status
        leaveRequest.setStatus("SUBMITTED");
        leaveRequest.setSubmittedAt(OffsetDateTime.now());

// 11. Save request
        LeaveRequest savedRequest = leaveRequestRepository.save(leaveRequest);
        entityManager.refresh(savedRequest);
// 12. Return response
        return leaveRequestMapper.toResponse(savedRequest);
        }

}
