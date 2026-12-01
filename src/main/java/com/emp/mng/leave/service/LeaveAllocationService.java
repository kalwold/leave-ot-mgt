
package com.emp.mng.leave.service;


import com.emp.mng.employee.entity.Employee;
import com.emp.mng.employee.repository.EmployeeRepository;
import com.emp.mng.leave.dto.LeaveAllocationRequest;
import com.emp.mng.leave.dto.LeaveAllocationResponse;
import com.emp.mng.leave.entity.LeavePolicy;
import com.emp.mng.leave.entity.LeaveTransaction;
import com.emp.mng.leave.entity.LeaveType;
import com.emp.mng.leave.repository.LeavePolicyRepository;
import com.emp.mng.leave.repository.LeaveTransactionRepository;
import com.emp.mng.leave.repository.LeaveTypeRepository;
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
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class LeaveAllocationService {

    private final EmployeeRepository employeeRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final LeavePolicyRepository leavePolicyRepository;
    private final LeaveTransactionRepository leaveTransactionRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final EntityManager entityManager;

    public LeaveAllocationResponse allocateLeave(
            LeaveAllocationRequest request
    ) {

        String username = SecurityContextHolder.getContext()
                .getAuthentication()
                .getName();

        User currentUser = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User account not found"));

        if (!Boolean.TRUE.equals(currentUser.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "User account is inactive");
        }

        List<String> roles = userRoleRepository
                .findAllByUser_Id(currentUser.getId())
                .stream()
                .map(userRole -> userRole.getRole().getRoleCode())
                .toList();

        if (!roles.contains("ADMIN")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only administrators can manually allocate leave");
        }

        if (request.getEmployeeId() == null
                || request.getLeaveTypeId() == null
                || request.getPolicyId() == null
                || request.getQuantity() == null
                || request.getTransactionDate() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Employee, leave type, policy, quantity and transaction date are required");
        }

        if (request.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Allocation quantity must be greater than zero");
        }

        if (request.getExpiresOn() != null
                && request.getExpiresOn().isBefore(
                request.getTransactionDate())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expiry date cannot be before transaction date");
        }

        Employee employee = employeeRepository.findById(
                        request.getEmployeeId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Employee not found"));

        if (!"ACTIVE".equals(employee.getEmploymentStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Leave cannot be allocated to an inactive employee");
        }

        LeaveType leaveType = leaveTypeRepository.findById(
                        request.getLeaveTypeId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Leave type not found"));

        LeavePolicy policy = leavePolicyRepository.findById(
                        request.getPolicyId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Leave policy not found"));

        if (!policy.getLeaveType().getId().equals(leaveType.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The selected policy does not belong to the selected leave type");
        }

        LocalDate transactionDate = request.getTransactionDate();

        if (transactionDate.isBefore(policy.getEffectiveFrom())
                || (policy.getEffectiveTo() != null
                && transactionDate.isAfter(policy.getEffectiveTo()))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The selected policy is not effective on the allocation date");
        }

        LeaveTransaction transaction = new LeaveTransaction();

        transaction.setEmployee(employee);
        transaction.setLeaveType(leaveType);
        transaction.setPolicy(policy);
        transaction.setTransactionType("ACCRUAL");
        transaction.setQuantity(request.getQuantity());
        transaction.setTransactionDate(transactionDate);
        transaction.setExpiresOn(request.getExpiresOn());
        transaction.setDescription(request.getDescription());
        transaction.setCreatedBy(currentUser);

        LeaveTransaction savedTransaction =
                leaveTransactionRepository.save(transaction);

        entityManager.refresh(savedTransaction);

        LeaveAllocationResponse response = new LeaveAllocationResponse();

        response.setTransactionId(savedTransaction.getId());
        response.setEmployeeId(employee.getId());
        response.setLeaveTypeId(leaveType.getId());
        response.setLeaveTypeCode(leaveType.getCode());
        response.setLeaveTypeName(leaveType.getName());
        response.setPolicyId(policy.getId());
        response.setTransactionType(savedTransaction.getTransactionType());
        response.setQuantity(savedTransaction.getQuantity());
        response.setTransactionDate(savedTransaction.getTransactionDate());
        response.setExpiresOn(savedTransaction.getExpiresOn());
        response.setDescription(savedTransaction.getDescription());
        response.setCreatedByUsername(currentUser.getUsername());
        response.setCreatedAt(savedTransaction.getCreatedAt());

        return response;
    }
}
