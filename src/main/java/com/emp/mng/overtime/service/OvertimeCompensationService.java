package com.emp.mng.overtime.service;

import com.emp.mng.employee.entity.EmployeeSalaryHistory;
import com.emp.mng.employee.repository.EmployeeSalaryHistoryRepository;
import com.emp.mng.leave.entity.LeaveTransaction;
import com.emp.mng.leave.entity.LeaveType;
import com.emp.mng.leave.repository.LeaveTransactionRepository;
import com.emp.mng.leave.repository.LeaveTypeRepository;
import com.emp.mng.overtime.entity.OvertimeApproval;
import com.emp.mng.overtime.entity.OvertimeCompensation;
import com.emp.mng.overtime.entity.OvertimePolicy;
import com.emp.mng.overtime.entity.OvertimeRequest;
import com.emp.mng.overtime.repository.OvertimeCompensationRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional
public class OvertimeCompensationService {
    private final OvertimeCompensationRepository overtimeCompensationRepository;
    private final EmployeeSalaryHistoryRepository employeeSalaryHistoryRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final LeaveTransactionRepository leaveTransactionRepository;
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Africa/Addis_Ababa");
    public OvertimeCompensation createCompensation(OvertimeRequest overtimeRequest,
                                                   OvertimeApproval approval,
                                                   OvertimePolicy policy){

        if (overtimeCompensationRepository.existsByOvertimeApproval_Id(approval.getId())){
            throw new ResponseStatusException(HttpStatus.CONFLICT,  "Compensation has already been created for this approval");

        }

        BigDecimal approvedHours = approval.getVerifiedHours();
        if (approvedHours == null || approvedHours.compareTo(BigDecimal.ZERO)<=0){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Approved overtime hours must be greater than zero");
        }
        String compensationMethod = approval.getCompensationMethod();

        OvertimeCompensation compensation = new OvertimeCompensation();


        compensation.setOvertimeRequest(overtimeRequest);
        compensation.setOvertimeApproval(approval);
        compensation.setOvertimeCategory(policy.getOvertimeCategory());
        compensation.setOvertimePolicy(policy);
        compensation.setSegmentStartAt(approval.getVerifiedStartAt());
        compensation.setSegmentEndAt(approval.getVerifiedEndAt());
        compensation.setCompensationMethod(compensationMethod);
        compensation.setApprovedHours(approvedHours);

        compensation.setPaymentMultiplierSnapshot(
                policy.getPaymentMultiplier()
        );

        compensation.setCompensatoryMultiplierSnapshot(
                policy.getCompensatoryMultiplier()
        );

        compensation.setPaymentAmount(BigDecimal.ZERO);
        compensation.setCompensatoryHours(BigDecimal.ZERO);

        if ("PAYMENT".equals(compensationMethod)) {

            calculatePayment(compensation, overtimeRequest, policy, approval);

        }
        else if ("COMPENSATORY".equals(compensationMethod)) {

            if (!Boolean.TRUE.equals(policy.getAllowCompensatory())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "The selected overtime policy does not allow compensatory leave"
                );
            }
            BigDecimal multiplier = policy.getCompensatoryMultiplier();

            if (multiplier == null
                    || multiplier.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid compensatory multiplier"
                );
            }

            BigDecimal compensatoryHours =
                    approvedHours.multiply(multiplier)
                            .setScale(2, RoundingMode.HALF_UP);

            compensation.setCompensatoryHours(compensatoryHours);
            compensation.setPaymentStatus("NOT_APPLICABLE");
            compensation.setCalculationMethod(null);

        }
        else {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported compensation method"
            );
        }
        OvertimeCompensation savedCompensation =
                overtimeCompensationRepository.save(compensation);
        if ("COMPENSATORY".equalsIgnoreCase(compensationMethod)) {

            LeaveType compensatoryType =
                    leaveTypeRepository.findByCodeAndActiveTrue("COMPENSATORY")
                            .orElseThrow(() -> new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Compensatory Leave type not found or inactive"
                            ));

            if (!"HOURS".equalsIgnoreCase(
                    compensatoryType.getBalanceUnit())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Compensatory Leave must use HOURS as its balance unit"
                );
            }

            LeaveTransaction credit = new LeaveTransaction();

            credit.setEmployee(overtimeRequest.getEmployee());
            credit.setLeaveType(compensatoryType);
            credit.setTransactionType("ACCRUAL");
            credit.setQuantity(savedCompensation.getCompensatoryHours());
            credit.setTransactionDate(LocalDate.now(BUSINESS_ZONE));
            credit.setCreatedBy(approval.getApprover());

            credit.setDescription(
                    "Compensatory leave earned from overtime compensation #"
                            + savedCompensation.getId()
            );
            credit.setOvertimeCompensation(savedCompensation);
            leaveTransactionRepository.save(credit);
        }

        return savedCompensation;


    }


    private void calculatePayment(
            OvertimeCompensation compensation,
            OvertimeRequest overtimeRequest,
            OvertimePolicy policy,
            OvertimeApproval approval
    ) {
        String calculationMethod = approval.getCalculationMethod();
        if (calculationMethod == null || calculationMethod.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Payment calculation method is required"
            );
        }

        calculationMethod = calculationMethod.trim().toUpperCase(Locale.ROOT);
        BigDecimal hourlyRate;

        if ("FIXED_RATE".equals(calculationMethod)) {
            if (!Boolean.TRUE.equals(policy.getAllowFixedRate())
                    || policy.getFixedHourlyRate() == null
                    || policy.getFixedHourlyRate()
                    .compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "The selected policy does not allow a valid fixed hourly rate"
                );
            }
            hourlyRate = policy.getFixedHourlyRate();
            compensation.setFixedHourlyRateSnapshot(hourlyRate);
        }
        else if ("SALARY_BASED".equals(calculationMethod)) {
            if (!Boolean.TRUE.equals(policy.getAllowSalaryBased())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "The selected policy does not allow salary-based calculation"
                );
            }
            String salaryComponent = policy.getSalaryComponent();

            if (salaryComponent == null
                    || !"BASIC".equalsIgnoreCase(salaryComponent.trim())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Unsupported salary component. Currently only BASIC is supported."
                );
            }
            BigDecimal divisor = policy.getMonthlyHoursDivisor();
            if (divisor == null
                    || divisor.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "A valid monthly hours divisor is required"
                );
            }
            List<EmployeeSalaryHistory> salaryRecords =
                    employeeSalaryHistoryRepository.findApplicableSalaryHistory(
                            overtimeRequest.getEmployee().getId(),
                            overtimeRequest.getWorkDate()
                    );
            if (salaryRecords.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "No applicable salary history found for the overtime work date"
                );
            }

            EmployeeSalaryHistory salary = salaryRecords.getFirst();
            if (salary.getBasicSalary() == null ||
                    salary.getBasicSalary().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "A valid basic salary is required for salary-based calculation"
                );
            }
            hourlyRate = salary.getBasicSalary()
                    .divide(divisor, 6, RoundingMode.HALF_UP);

            compensation.setSalaryComponentSnapshot(
                    salaryComponent.trim().toUpperCase(Locale.ROOT)
            );
            compensation.setSalaryAmountSnapshot(salary.getBasicSalary());
            compensation.setMonthlyHoursDivisorSnapshot(divisor);
        }
        else {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Calculation method must be FIXED_RATE or SALARY_BASED"
            );
        }
        BigDecimal paymentMultiplier = policy.getPaymentMultiplier();
        if (paymentMultiplier == null
                || paymentMultiplier.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid payment multiplier"
            );
        }
        BigDecimal paymentAmount =
                approval.getVerifiedHours()
                        .multiply(hourlyRate)
                        .multiply(paymentMultiplier)
                        .setScale(2, RoundingMode.HALF_UP);

        compensation.setCalculationMethod(calculationMethod);
        compensation.setCalculatedHourlyRate(hourlyRate);
        compensation.setPaymentAmount(paymentAmount);
        compensation.setPaymentStatus("APPROVED");;

    }
}
