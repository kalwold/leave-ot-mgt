package com.emp.mng.leave.service;

import com.emp.mng.leave.dto.LeaveTransactionResponse;
import com.emp.mng.leave.entity.LeaveTransaction;
import com.emp.mng.leave.repository.LeaveTransactionRepository;
import com.emp.mng.user.entity.User;
import com.emp.mng.user.repository.UserRepository;
import com.emp.mng.user.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaveTransactionHistoryService {
    private final LeaveTransactionRepository leaveTransactionRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

    @Transactional(readOnly = true)
    public List<LeaveTransactionResponse> getTransactionHistory(){
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByUsername(username)
                .orElseThrow(()-> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));

        if (!Boolean.TRUE.equals(currentUser.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Your account is inactive"
            );
        }
        List<String> roles = userRoleRepository.findAllByUser_Id(currentUser.getId())
                .stream()
                .map(userRole -> userRole.getRole().getRoleCode())
                .toList();

        List<LeaveTransaction> transactions;

        if (roles.contains("ADMIN")) {
            transactions = leaveTransactionRepository
                    .findAllByOrderByTransactionDateDescIdDesc();

        }else if (roles.contains("MANAGER")) {
            if (currentUser.getEmployee() == null ||
            currentUser.getEmployee().getDepartment() == null){
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Manager is not assigned to a department"
                );
            }
            Long departmentId = currentUser.getEmployee()
                    .getDepartment().getId();

            transactions = leaveTransactionRepository
                    .findAllByEmployee_Department_IdOrderByTransactionDateDescIdDesc(
                            departmentId
                    );
        } else if (roles.contains("EMPLOYEE")) {

            if (currentUser.getEmployee() == null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User is not linked to an employee"
                );
            }

            transactions = leaveTransactionRepository
                    .findAllByEmployee_IdOrderByTransactionDateDescIdDesc(
                            currentUser.getEmployee().getId()
                    );

        } else {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You do not have permission to view leave transaction history"
            );
        }
        return transactions.stream()
                .map(this::mapToResponse)
                .toList();
    }
    private LeaveTransactionResponse mapToResponse(
            LeaveTransaction transaction
    ) {
        LeaveTransactionResponse response = new LeaveTransactionResponse();

        response.setId(transaction.getId());

        response.setEmployeeId(transaction.getEmployee().getId());
        response.setEmployeeNo(transaction.getEmployee().getEmployeeNo());
        response.setEmployeeName(transaction.getEmployee().getFullName());

        response.setLeaveTypeId(transaction.getLeaveType().getId());
        response.setLeaveTypeCode(transaction.getLeaveType().getCode());
        response.setLeaveTypeName(transaction.getLeaveType().getName());
        response.setBalanceUnit(transaction.getLeaveType().getBalanceUnit());

        response.setTransactionType(transaction.getTransactionType());
        response.setAdjustmentEffect(transaction.getAdjustmentEffect());
        response.setQuantity(transaction.getQuantity());
        response.setTransactionDate(transaction.getTransactionDate());
        response.setExpiresOn(transaction.getExpiresOn());

        if (transaction.getLeaveRequest() != null) {
            response.setLeaveRequestId(
                    transaction.getLeaveRequest().getId()
            );
        }

        if (transaction.getSourceTransaction() != null) {
            response.setSourceTransactionId(
                    transaction.getSourceTransaction().getId()
            );
        }

        if (transaction.getOvertimeCompensation() != null) {
            response.setOvertimeCompensationId(
                    transaction.getOvertimeCompensation().getId()
            );
        }

        response.setDescription(transaction.getDescription());

        if (transaction.getCreatedBy() != null) {
            response.setCreatedByUserId(
                    transaction.getCreatedBy().getId()
            );
            response.setCreatedByUsername(
                    transaction.getCreatedBy().getUsername()
            );
        }

        response.setCreatedAt(transaction.getCreatedAt());

        return response;
    }
}
