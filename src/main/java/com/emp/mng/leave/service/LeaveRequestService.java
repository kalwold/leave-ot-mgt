package com.emp.mng.leave.service;

import com.emp.mng.employee.entity.Employee;
import com.emp.mng.employee.repository.EmployeeRepository;
import com.emp.mng.leave.dto.LeaveRequestRequest;
import com.emp.mng.leave.dto.LeaveRequestResponse;
import com.emp.mng.leave.entity.LeavePolicy;
import com.emp.mng.leave.entity.LeaveRequest;
import com.emp.mng.leave.entity.LeaveType;
import com.emp.mng.leave.repository.LeavePolicyRepository;
import com.emp.mng.leave.repository.LeaveRequestRepository;
import com.emp.mng.leave.repository.LeaveTypeRepository;
import com.emp.mng.schedule.service.LeaveDayCalculator;
import com.emp.mng.user.entity.Role;
import com.emp.mng.user.entity.User;
import com.emp.mng.user.entity.UserRole;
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
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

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
    private final LeaveUsageService leaveUsageService;

    private User getAuthenticatedUser(){
        String username = Objects.requireNonNull(SecurityContextHolder.getContext()
                        .getAuthentication())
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
//        BigDecimal requestedDays = leaveDayCalculator.calculateWorkingDays(
//                employee.getDepartment().getId(),
//                request.getRequestedStartDate(),
//                request.getRequestedEndDate()
//        );
        BigDecimal requestedDays = BigDecimal.ZERO;
        BigDecimal requestedCompHours = BigDecimal.ZERO;

        String balanceUnit = leaveType.getBalanceUnit();

        if ("DAYS".equalsIgnoreCase(balanceUnit)) {

            requestedDays = leaveDayCalculator.calculateWorkingDays(
                    employee.getDepartment().getId(),
                    request.getRequestedStartDate(),
                    request.getRequestedEndDate()
            );

            if (requestedDays.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "The requested date range contains no working days"
                );
            }

        } else if ("HOURS".equalsIgnoreCase(balanceUnit)) {

            BigDecimal scheduledHours =
                    leaveDayCalculator.calculateWorkingHours(
                            employee.getDepartment().getId(),
                            request.getRequestedStartDate(),
                            request.getRequestedEndDate()
                    );

            if (scheduledHours.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "The requested date range contains no working hours"
                );
            }

            String requestType = request.getCompensatoryRequestType();

            if (requestType == null || requestType.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Compensatory request type is required"
                );
            }

            if (requestedCompHours.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Requested hours must be greater than zero"
                );
            }

            switch (requestType.trim().toUpperCase()) {

                case "FULL_DAY" -> requestedCompHours = scheduledHours;

                case "HALF_DAY" -> {

                    if (!request.getRequestedStartDate()
                            .equals(request.getRequestedEndDate())) {
                        throw new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Half-day compensatory requests must cover one date"
                        );
                    }

                    requestedCompHours =
                            leaveDayCalculator.calculateHalfDayWorkingHours(
                                    employee.getDepartment().getId(),
                                    request.getRequestedStartDate(),
                                    request.getRequestedEndDate()
                            );
                }

                case "CUSTOM_HOURS" -> {

                    if (!request.getRequestedStartDate()
                            .equals(request.getRequestedEndDate())) {
                        throw new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Custom-hours compensatory requests must cover one date"
                        );
                    }
                    if (request.getRequestedStartTime() == null
                            || request.getRequestedEndTime() == null) {
                        throw new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Start time and end time are required for custom-hours requests"
                        );
                    }

                    requestedCompHours =
                            leaveDayCalculator.calculateCustomWorkingHours(
                                    request.getRequestedStartDate(),
                                    employee.getDepartment().getId(),
                                    request.getRequestedStartTime(),
                                    request.getRequestedEndTime()
                            );
//                    if (request.getRequestedCompHours() == null
//                            || request.getRequestedCompHours()
//                            .compareTo(BigDecimal.ZERO) <= 0) {
//                        throw new ResponseStatusException(
//                                HttpStatus.BAD_REQUEST,
//                                "Requested compensatory hours must be greater than zero"
//                        );
//                    }

                 //   requestedCompHours = request.getRequestedCompHours();

                    if (requestedCompHours.compareTo(scheduledHours) > 0) {
                        throw new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Requested hours exceed scheduled working hours"
                        );
                    }
                }

                default -> throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid compensatory request type"
                );
            }

        } else if ("NONE".equalsIgnoreCase(balanceUnit)) {

            requestedDays = leaveDayCalculator.calculateWorkingDays(
                    employee.getDepartment().getId(),
                    request.getRequestedStartDate(),
                    request.getRequestedEndDate()
            );

            if (requestedDays.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "The requested date range contains no working days"
                );
            }

        } else {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported leave balance unit: " + balanceUnit
            );
        }



        List<String> blockingStatuses = List.of(
                "SUBMITTED",
                "PENDING",
                "APPROVED",
                "PARTIALLY_APPROVED"
        );

//        boolean hasOverlap =
//                leaveRequestRepository
//                        .existsByEmployee_IdAndStatusInAndRequestedStartDateLessThanEqualAndRequestedEndDateGreaterThanEqual(
//                                employee.getId(),
//                                blockingStatuses,
//                                request.getRequestedEndDate(),
//                                request.getRequestedStartDate()
//                        );

        boolean hasOverlap = false;

        if (!"HOURS".equalsIgnoreCase(balanceUnit)) {

            hasOverlap = leaveRequestRepository
                    .existsByEmployee_IdAndStatusInAndRequestedStartDateLessThanEqualAndRequestedEndDateGreaterThanEqual(
                            employee.getId(),
                            blockingStatuses,
                            request.getRequestedEndDate(),
                            request.getRequestedStartDate()
                    );
        }

        if (hasOverlap) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The employee already has a leave request overlapping these dates"
            );
        }
// 9. Set calculated days
        leaveRequest.setRequestedDays(requestedDays);
        leaveRequest.setRequestedCompHours(requestedCompHours);

// 10. Set initial status
        leaveRequest.setStatus("SUBMITTED");
        leaveRequest.setSubmittedAt(OffsetDateTime.now());

// 11. Save request
        LeaveRequest savedRequest = leaveRequestRepository.save(leaveRequest);
        entityManager.refresh(savedRequest);
// 12. Return response
        return leaveRequestMapper.toResponse(savedRequest);
        }
        public LeaveRequestResponse getRequestById(Long requestId){
        User currentUser = getAuthenticatedUser();
        LeaveRequest leaveRequest = leaveRequestRepository.findById(requestId)
                .orElseThrow(()-> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Leave request not found"
                ));

        List<String> roles = userRoleRepository.findAllByUser_Id(currentUser.getId())
                .stream()
                .map(userRole -> userRole.getRole().getRoleCode())
                .toList();

            boolean isAdmin = roles.contains("ADMIN");
            boolean isManager = roles.contains("MANAGER");
            boolean isEmployee = roles.contains("EMPLOYEE");

            if (!isAdmin && !isManager && !isEmployee) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You are not authorized to view this leave request"
                );}
                // Admin can view requests across all departments
                if (isAdmin) {
                    return leaveRequestMapper.toResponse(leaveRequest);
                }

                Employee currentEmployee = currentUser.getEmployee();

                if (currentEmployee == null || currentEmployee.getDepartment() == null) {
                    throw new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "Your account is not associated with a department"
                    );
                }
                if (leaveRequest.getEmployee().getDepartment() == null ||
                        !currentEmployee.getDepartment().getId()
                                .equals(leaveRequest.getEmployee().getDepartment().getId()))
                 {
                    throw new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "You can only view leave requests within your department"
                    );
                }

            // An employee can view their own request or one they submitted
            if (isEmployee && !isManager) {

                boolean isRequestOwner = leaveRequest.getEmployee().getId()
                        .equals(currentEmployee.getId());

                boolean isSubmitter = leaveRequest.getSubmittedBy() != null
                        && leaveRequest.getSubmittedBy().getId().equals(currentUser.getId());

                if (!isRequestOwner && !isSubmitter) {
                    throw new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "You can only view your own leave requests or requests you submitted"
                    );
                }
            }

            return leaveRequestMapper.toResponse(leaveRequest);
        }
        public List<LeaveRequestResponse> getMyRequests(){
        User currentUser = getAuthenticatedUser();
        Employee employee = currentUser.getEmployee();

            if (employee == null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Your account is not associated with an employee"
                );
            }
            List<LeaveRequest> requests = leaveRequestRepository.findAllByEmployee_IdOrSubmittedBy_Id(employee.getId(), currentUser.getId());
            return requests.stream()
                    .map(leaveRequestMapper::toResponse)
                    .toList();
        }
        public List<LeaveRequestResponse> getDepartmentRequests(){

        User currentUser = getAuthenticatedUser();
        List<String> roles = userRoleRepository.findAllByUser_Id(currentUser.getId())
                .stream()
                .map(userRole -> userRole.getRole().getRoleCode())
                .toList();
            boolean isAdmin = roles.contains("ADMIN");
            boolean isManager = roles.contains("MANAGER");
            List<LeaveRequest> requests;

            if (isAdmin) {
                // Admin can view all leave requests
                requests = leaveRequestRepository.findAll();
            }else if (isManager){
                Employee managerEmployee = currentUser.getEmployee();
                if (managerEmployee == null
                        || managerEmployee.getDepartment() == null) {
                    throw new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "Manager is not assigned to a department"
                    );
                }
                // Manager can only view requests from their department
                requests = leaveRequestRepository.findAllByEmployee_Department_Id(
                        managerEmployee.getDepartment().getId()
                );
            }else {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only managers and administrators can view department leave requests"
                );
            }
            return requests.stream()
                    .map(leaveRequestMapper::toResponse)
                    .toList();
        }
public LeaveRequestResponse cancelRequest(Long requestId) {
    User currentUser = getAuthenticatedUser();
    LeaveRequest leaveRequest = leaveRequestRepository.findById(requestId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Leave Request not found"));
    List<String> roles = userRoleRepository.findAllByUser_Id(currentUser.getId())
            .stream()
            .map(UserRole::getRole)
            .map(Role::getRoleCode)
            .toList();


    boolean isAdmin = roles.contains("ADMIN");
    boolean isManager = roles.contains("MANAGER");
    boolean isEmployee = roles.contains("EMPLOYEE");

    if (!isAdmin && !isManager && !isEmployee) {
        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You are not authorized to cancel leave requests"
        );

    }

    if (!isAdmin){
        Employee currentEmployee = currentUser.getEmployee();
        if (currentEmployee == null
                || currentEmployee.getDepartment() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is not associated with a department"
            );
        }
        if (isManager) {

            if (leaveRequest.getEmployee().getDepartment() == null
                    || !currentEmployee.getDepartment().getId()
                    .equals(leaveRequest.getEmployee()
                            .getDepartment().getId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only cancel requests within your department"
                );
            }

        } else {

            boolean isOwner = leaveRequest.getEmployee().getId()
                    .equals(currentEmployee.getId());

            boolean isSubmitter = leaveRequest.getSubmittedBy() != null
                    && leaveRequest.getSubmittedBy().getId()
                    .equals(currentUser.getId());

            if (!isOwner && !isSubmitter) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only cancel your own requests or requests you submitted"
                );
            }
        }
      }
    String status = leaveRequest.getStatus();
    if (!"SUBMITTED".equals(status)
            && !"APPROVED".equals(status)
            && !"PARTIALLY_APPROVED".equals(status)){
        throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "This leave request cannot be cancelled"
        );
}
    if ("APPROVED".equals(status)
            || "PARTIALLY_APPROVED".equals(status)) {

        LocalDate today = LocalDate.now(
                ZoneId.of("Africa/Addis_Ababa")
        );
        if (leaveRequest.getApprovedStartDate() == null ||
                !leaveRequest.getApprovedStartDate().isAfter(today)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Approved leave can only be cancelled before its start date"
            );
        }
        if ("ANNUAL".equalsIgnoreCase(
                leaveRequest.getLeaveType().getCode())) {

            leaveUsageService.reverseAnnualLeaveUsage(
                    leaveRequest.getId(),
                    currentUser,
                    "Cancellation of leave request #" + requestId
            );
        }
    }
    leaveRequest.setStatus("CANCELLED");
    leaveRequest.setCompletedAt(OffsetDateTime.now());

    LeaveRequest savedRequest = leaveRequestRepository.save(leaveRequest);
    return leaveRequestMapper.toResponse(savedRequest);

    }
}

