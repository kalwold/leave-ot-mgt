package com.emp.mng.leave.service;

import com.emp.mng.employee.repository.EmployeeRepository;
import com.emp.mng.leave.dto.LeaveBalanceResponse;
import com.emp.mng.leave.entity.LeaveTransaction;
import com.emp.mng.leave.repository.LeaveTransactionRepository;
import com.emp.mng.leave.repository.LeaveTypeRepository;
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
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LeaveBalanceService {
    private final LeaveTransactionRepository leaveTransactionRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final EmployeeRepository employeeRepository;

    private final LeaveTypeRepository leaveTypeRepository;

    public LeaveBalanceResponse calculateBalance(
            Long employeeId,
            Long leaveTypeId
    ) {
        validateBalanceAccess(employeeId);

        return calculateBalanceInternal(employeeId, leaveTypeId,LocalDate.now(ZoneId.of("Africa/Addis_Ababa")));
    }

    public BigDecimal calculateAvailableBalanceForAccrual(
            Long employeeId,
            Long leaveTypeId,
            LocalDate asOfDate
    ) {
        return calculateBalanceInternal(employeeId, leaveTypeId, asOfDate)
                .getAvailableBalance();
    }
    private LeaveBalanceResponse calculateBalanceInternal(
            Long employeeId,
            Long leaveTypeId,
            LocalDate asOfDate
    )  {
        validateBalanceAccess(employeeId);
//        List<LeaveTransaction> transactions = leaveTransactionRepository
//                .findAllByEmployee_IdAndLeaveType_IdOrderByTransactionDateAscIdAsc(employeeId, leaveTypeId);
        List<LeaveTransaction> transactions =
                leaveTransactionRepository
                        .findAllByEmployee_IdAndLeaveType_IdAndTransactionDateLessThanEqualOrderByTransactionDateAscIdAsc(
                                employeeId,
                                leaveTypeId,
                                asOfDate
                                //LocalDate.now(java.time.ZoneId.of("Africa/Addis_Ababa"))
                        );

        if (transactions.isEmpty()) {
            var leaveType = leaveTypeRepository.findById(leaveTypeId)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Leave type not found"));

            LeaveBalanceResponse response = new LeaveBalanceResponse();

            response.setEmployeeId(employeeId);
            response.setLeaveTypeId(leaveTypeId);
            response.setLeaveTypeCode(leaveType.getCode());
            response.setLeaveTypeName(leaveType.getName());

            response.setTotalAccrued(BigDecimal.ZERO);
            response.setTotalUsed(BigDecimal.ZERO);
            response.setTotalExpired(BigDecimal.ZERO);
            response.setTotalAdjusted(BigDecimal.ZERO);
            response.setAvailableBalance(BigDecimal.ZERO);

            return response;        }
        BigDecimal totalAccrued = BigDecimal.ZERO;
        BigDecimal totalUsed = BigDecimal.ZERO;
        BigDecimal totalExpired = BigDecimal.ZERO;
        BigDecimal totalAdjusted = BigDecimal.ZERO;
        BigDecimal availableBalance = BigDecimal.ZERO;

        for (LeaveTransaction transaction : transactions) {
            BigDecimal quantity = transaction.getQuantity();
            String type = transaction.getTransactionType();

            switch (type) {
                case "ACCRUAL" -> {
                    totalAccrued = totalAccrued.add(quantity);
                    availableBalance = availableBalance.add(quantity);
                }
                case "CARRY_FORWARD_IN" -> {
                    totalAccrued = totalAccrued.add(quantity);
                    availableBalance = availableBalance.add(quantity);

                }
                case "USAGE" -> {
                    totalUsed = totalUsed.add(quantity);
                    availableBalance = availableBalance.subtract(quantity);
                }
                case "EXPIRY" -> {
                    totalExpired = totalExpired.add(quantity);
                    availableBalance = availableBalance.subtract(quantity);
                }
                case "CARRY_FORWARD_OUT" -> availableBalance = availableBalance.subtract(quantity);


                case "ADJUSTMENT" -> {

                    if ("CREDIT".equals(transaction.getAdjustmentEffect())) {
                        totalAdjusted = totalAdjusted.add(quantity);
                        availableBalance = availableBalance.add(quantity);
                    } else if ("DEBIT".equals(transaction.getAdjustmentEffect())) {
                        totalAdjusted = totalAdjusted.subtract(quantity);
                        availableBalance = availableBalance.subtract(quantity);
                    } else {
                        throw new IllegalStateException(
                                "Adjustment transaction has invalid adjustment effect");
                    }
                }
                case "REVERSAL" -> {
                    LeaveTransaction source = transaction.getSourceTransaction();
                    if (source == null) {
                        throw new IllegalStateException("Reversal transaction must reference its source transaction");
                    }
                    BigDecimal sourceEffect = getTransactionEffect(source);
                    BigDecimal reversalEffect = sourceEffect.negate();

                    availableBalance = availableBalance.add(reversalEffect);

                    if ("USAGE".equals(source.getTransactionType())) {
                        totalUsed = totalUsed.subtract(quantity);
                    } else if ("EXPIRY".equals(source.getTransactionType())) {
                        totalExpired = totalExpired.subtract(quantity);
                    } else if ("ADJUSTMENT".equals(source.getTransactionType())) {
                        if ("CREDIT".equals(source.getAdjustmentEffect())) {
                            totalAdjusted = totalAdjusted.subtract(quantity);
                        } else if ("DEBIT".equals(source.getAdjustmentEffect())) {
                            totalAdjusted = totalAdjusted.add(quantity);
                        }
                    }

                }
                case "LEAVE_RECORDED" -> {
                    // Not included until its business meaning is defined.
                }

                default -> throw new IllegalStateException(
                        "Unsupported transaction type: " + type);


            }
        }
        LeaveTransaction firstTransaction = transactions.get(0);

        LeaveBalanceResponse response = new LeaveBalanceResponse();

        response.setEmployeeId(employeeId);
        response.setLeaveTypeId(leaveTypeId);
        response.setLeaveTypeCode(
                firstTransaction.getLeaveType().getCode());
        response.setLeaveTypeName(
                firstTransaction.getLeaveType().getName());

        response.setTotalAccrued(totalAccrued);
        response.setTotalUsed(totalUsed);
        response.setTotalExpired(totalExpired);
        response.setTotalAdjusted(totalAdjusted);
        response.setAvailableBalance(availableBalance);

        return response;
    }

    private BigDecimal getTransactionEffect(
            LeaveTransaction transaction
    ) {
        BigDecimal quantity = transaction.getQuantity();
        return switch (transaction.getTransactionType()) {
            case "ACCRUAL", "CARRY_FORWARD_IN" -> quantity;
            case "USAGE", "EXPIRY", "CARRY_FORWARD_OUT" -> quantity.negate();
            case "ADJUSTMENT" -> {
                if ("CREDIT".equals(transaction.getAdjustmentEffect())) {
                    yield quantity;
                } else if ("DEBIT".equals(transaction.getAdjustmentEffect())) {
                    yield quantity.negate();
                } else {
                    throw new IllegalStateException(
                            "Invalid adjustment effect");
                }
            }

            case "REVERSAL" -> {
                if (transaction.getSourceTransaction() == null) {
                    throw new IllegalStateException(
                            "Reversal transaction has no source");
                }

                yield getTransactionEffect(
                        transaction.getSourceTransaction()).negate();
            }

            case "LEAVE_RECORDED" -> BigDecimal.ZERO;

            default -> throw new IllegalStateException(
                    "Unsupported transaction type");
        };

    }

    private void validateBalanceAccess(Long employeeId) {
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
        boolean isAdmin = roles.contains("ADMIN");
        boolean isManager = roles.contains("MANAGER");

        if (isAdmin) {
            return;
        }
        var targetEmployee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Employee not found"));

if (isManager) {
    Long managerDepartmentId = currentUser.getEmployee()
            .getDepartment().getId();

    Long targetDepartmentId = targetEmployee
            .getDepartment().getId();

    if (!managerDepartmentId.equals(targetDepartmentId)) {
        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You can only view leave balances for employees in your department");
    }

    return;

}
        if (currentUser.getEmployee() == null
                || !currentUser.getEmployee().getId().equals(employeeId)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only view your own leave balance");
        }
}
    }
