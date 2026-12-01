package com.emp.mng.leave.service;

import com.emp.mng.employee.entity.Employee;
import com.emp.mng.employee.repository.EmployeeRepository;
import com.emp.mng.leave.entity.LeavePolicy;
import com.emp.mng.leave.entity.LeaveTransaction;
import com.emp.mng.leave.repository.LeavePolicyRepository;
import com.emp.mng.leave.repository.LeaveTransactionRepository;
import com.emp.mng.system.repository.SystemSettingRepository;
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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MonthlyLeaveAccrualService {
    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Africa/Addis_Ababa");

    private final LeavePolicyRepository leavePolicyRepository;
    private final LeaveTransactionRepository leaveTransactionRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveBalanceService leaveBalanceService;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final SystemSettingRepository systemSettingRepository;


    private void validateAdminAccess() {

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
                    "Only administrators can process monthly leave accruals");
        }
    }

    @Transactional
    public void processMonthlyAccruals() {

        validateAdminAccess();
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        LocalDate systemStartDate = getAccrualStartDate();

        // Find policies applicable today; process eligible missed accrual months.
//        List<LeavePolicy> policies =
//                leavePolicyRepository.findMonthlyAccrualPolicies(today);
        if (systemStartDate.isAfter(today)) {
            return;
        }

        List<LeavePolicy> policies =
                leavePolicyRepository.findMonthlyAccrualPoliciesForPeriod(
                        systemStartDate,
                        today
                );

        for (LeavePolicy policy : policies) {


            if (policy.getEntitlementDays()==null
            || policy.getEntitlementDays().compareTo(BigDecimal.ZERO) <= 0){
                continue;
            }
            BigDecimal monthlyAmount = policy.getEntitlementDays().divide(BigDecimal.valueOf(12), 2,
                    RoundingMode.HALF_UP);

            List<Employee> employees =
                    employeeRepository.findAllByEmploymentStatus("ACTIVE");
            for (Employee employee : employees) {

                LocalDate firstEligibleDate =
                        getFirstEligibleAccrualDate(
                                policy,
                                employee,
                                systemStartDate
                        );

                if (firstEligibleDate == null || firstEligibleDate.isAfter(today)) {
                    continue;
                }

                YearMonth currentMonth = YearMonth.from(firstEligibleDate);
                YearMonth lastMonth = YearMonth.from(today);

                while (!currentMonth.isAfter(lastMonth)) {

                    LocalDate accrualDate =
                            currentMonth.atDay(policy.getAccrualDay());
//                    if (policy.getEffectiveTo() != null
//                            && accrualDate.isAfter(policy.getEffectiveTo())) {
//                        currentMonth = currentMonth.plusMonths(1);
//                        continue;
//                    }
                    if (accrualDate.isBefore(policy.getEffectiveFrom())
                            || (policy.getEffectiveTo() != null
                            && accrualDate.isAfter(policy.getEffectiveTo()))) {

                        currentMonth = currentMonth.plusMonths(1);
                        continue;
                    }

                    if (accrualDate.isBefore(firstEligibleDate)
                            || accrualDate.isAfter(today)) {
                        currentMonth = currentMonth.plusMonths(1);
                        continue;
                    }

                    String accrualDescription =
                            "Automatic monthly annual leave accrual for "
                                    + currentMonth;

                    boolean alreadyProcessed =
                            leaveTransactionRepository
                                    .existsByEmployee_IdAndLeaveType_IdAndPolicy_IdAndTransactionTypeAndTransactionDateAndDescription(
                                            employee.getId(),
                                            policy.getLeaveType().getId(),
                                            policy.getId(),
                                            "ACCRUAL",
                                            accrualDate,
                                            accrualDescription
                                    );

                    if (!alreadyProcessed) {

                        BigDecimal accrualAmount = monthlyAmount;

                        if (policy.getMaximumBalanceDays() != null) {

                            BigDecimal currentBalance =
                                    leaveBalanceService.calculateAvailableBalanceForAccrual(
                                            employee.getId(),
                                            policy.getLeaveType().getId(),
                                            accrualDate
                                    );

                            BigDecimal remainingCapacity =
                                    policy.getMaximumBalanceDays()
                                            .subtract(currentBalance);

                            if (remainingCapacity.compareTo(BigDecimal.ZERO) <= 0) {
                                currentMonth = currentMonth.plusMonths(1);
                                continue;
                            }

                            accrualAmount = monthlyAmount.min(remainingCapacity);
                        }

                        if (accrualAmount.compareTo(BigDecimal.ZERO) > 0) {

                            LeaveTransaction transaction = new LeaveTransaction();

                            transaction.setEmployee(employee);
                            transaction.setLeaveType(policy.getLeaveType());
                            transaction.setPolicy(policy);
                            transaction.setTransactionType("ACCRUAL");
                            transaction.setQuantity(accrualAmount);
                            transaction.setTransactionDate(accrualDate);

                            if (policy.getExpiryMonths() != null
                                    && policy.getExpiryMonths() > 0) {

                                transaction.setExpiresOn(
                                        accrualDate.plusMonths(policy.getExpiryMonths())
                                );
                            }

                            transaction.setDescription(accrualDescription);

                            leaveTransactionRepository.save(transaction);
                        }
                    }

                    currentMonth = currentMonth.plusMonths(1);
                }
            }

//            for (Employee employee : employees) {
//                LocalDate firstEligibleDate =
//                        getFirstEligibleAccrualDate(
//                                policy,
//                                employee,
//                                systemStartDate
//                        );
//
//                if (firstEligibleDate == null || firstEligibleDate.isAfter(today)) {
//                    continue;
//                }
//                String accrualDescription =
//                        "Automatic monthly annual leave accrual for "
//                                + YearMonth.from(today);
//                boolean alreadyProcessed = leaveTransactionRepository
//                        .existsByEmployee_IdAndLeaveType_IdAndPolicy_IdAndTransactionTypeAndTransactionDateAndDescription(
//                                employee.getId(),
//                                policy.getLeaveType().getId(),
//                                policy.getId(),
//                                "ACCRUAL",
//                                today,
//                                accrualDescription);
//                if (alreadyProcessed){continue;}
//
//                LeaveTransaction transaction = new LeaveTransaction();
//                transaction.setEmployee(employee);
//                transaction.setLeaveType(policy.getLeaveType());
//                transaction.setPolicy(policy);
//                transaction.setTransactionType("ACCRUAL");
//
//                BigDecimal accrualAmount = monthlyAmount;
//
//                if (policy.getMaximumBalanceDays() != null) {
//
//                    BigDecimal currentBalance =
//                            leaveBalanceService.calculateAvailableBalanceForAccrual(
//                                    employee.getId(),
//                                    policy.getLeaveType().getId()
//                            );
//
//                    BigDecimal remainingCapacity =
//                            policy.getMaximumBalanceDays().subtract(currentBalance);
//
//                    if (remainingCapacity.compareTo(BigDecimal.ZERO) <= 0) {
//                        continue;
//                    }
//
//                    accrualAmount = monthlyAmount.min(remainingCapacity);
//                }
//
//                if (accrualAmount.compareTo(BigDecimal.ZERO) <= 0) {
//                    continue;
//                }
//
//                transaction.setQuantity(accrualAmount);
//                transaction.setTransactionDate(today);
//
//                if (policy.getExpiryMonths() != null
//                && policy.getExpiryMonths()>0){
//                    transaction.setExpiresOn(
//                            today.plusMonths(policy.getExpiryMonths())
//                    );
//                }
//                transaction.setDescription(accrualDescription);
//
//                leaveTransactionRepository.save(transaction);
//            }



        }



    }

    private LocalDate getAccrualStartDate() {

        String settingValue = systemSettingRepository
                .findBySettingKey("LEAVE_ACCRUAL_START_DATE")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "LEAVE_ACCRUAL_START_DATE system setting is missing"
                ))
                .getSettingValue();

        try {
            return LocalDate.parse(
                    settingValue.replace("\"", "").trim()
            );
        } catch (DateTimeParseException ex) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Invalid LEAVE_ACCRUAL_START_DATE setting"
            );
        }
    }

    private LocalDate getFirstEligibleAccrualDate(
            LeavePolicy policy,
            Employee employee,
            LocalDate systemStartDate
    ) {

        LocalDate employeeStartDate = employee.getEmploymentDate();

        if (employeeStartDate == null
                || policy.getEffectiveFrom() == null
                || systemStartDate == null) {
            return null;
        }

        Integer accrualDay = policy.getAccrualDay();

        if (accrualDay == null || accrualDay < 1 || accrualDay > 28) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Monthly accrual day must be between 1 and 28"
            );
        }

        LocalDate eligibleStartDate = systemStartDate;

        if (policy.getEffectiveFrom().isAfter(eligibleStartDate)) {
            eligibleStartDate = policy.getEffectiveFrom();
        }

        if (employeeStartDate.isAfter(eligibleStartDate)) {
            eligibleStartDate = employeeStartDate;
        }

        YearMonth eligibleMonth = YearMonth.from(eligibleStartDate);

        if (eligibleStartDate.getDayOfMonth() > accrualDay) {
            eligibleMonth = eligibleMonth.plusMonths(1);
        }

        return eligibleMonth.atDay(accrualDay);
    }

}
