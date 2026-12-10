package com.emp.mng.employee.service;

import com.emp.mng.employee.dto.EmployeeSalaryRequest;
import com.emp.mng.employee.dto.EmployeeSalaryResponse;
import com.emp.mng.employee.entity.Employee;
import com.emp.mng.employee.entity.EmployeeSalaryHistory;
import com.emp.mng.employee.repository.EmployeeRepository;
import com.emp.mng.employee.repository.EmployeeSalaryHistoryRepository;
import com.emp.mng.user.entity.User;
import com.emp.mng.user.repository.UserRepository;
import com.emp.mng.user.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class EmployeeSalaryService {
    private final EmployeeSalaryHistoryRepository salaryHistoryRepository;
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

    private User validateAdminAccess() {

        String username = SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getName();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "User not found"
                ));

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Inactive users cannot manage employee salaries"
            );
        }

        if (!userRoleRepository.existsByUser_IdAndRoleCode(
                user.getId(), "ADMIN")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only administrators can manage employee salaries"
            );
        }

        return user;
    }

    public EmployeeSalaryResponse addSalary(EmployeeSalaryRequest request) {
        User currentUser = validateAdminAccess();
        if (request.getBasicSalary() == null || request.getBasicSalary().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Basic salary must be greater than zero"
            );
        }
        if (request.getEffectiveFrom() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Effective Date is Required");
        }

        Employee employee = employeeRepository
                .findById(request.getEmployeeId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Employee not found"
                ));

        List<EmployeeSalaryHistory> history =
                salaryHistoryRepository
                        .findAllByEmployee_IdOrderByEffectiveFromDesc(
                                employee.getId()
                        );

        LocalDate effectiveFrom = request.getEffectiveFrom();
        if (!history.isEmpty()) {
            EmployeeSalaryHistory latest = history.getFirst();
            if (!effectiveFrom.isAfter(latest.getEffectiveFrom())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "New salary effective date must be after the latest salary record");
            }
            if (latest.getEffectiveTo() != null && !effectiveFrom.isAfter(latest.getEffectiveTo())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Salary effective date overlaps an existing salary period");
            }

        }
            List<EmployeeSalaryHistory> openRecords =
                    salaryHistoryRepository
                            .findOpenSalaryHistoryForUpdate(employee.getId());
            if (openRecords.size() > 1) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Multiple open salary records exist for this employee"
                );
            }
            if (!openRecords.isEmpty()) {
                EmployeeSalaryHistory previous = openRecords.getFirst();
                if (!effectiveFrom.isAfter(previous.getEffectiveFrom())) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "New salary must start after the previous salary start date"
                    );
                }
//                previous.setEffectiveTo(effectiveFrom.minusDays(1));
//                salaryHistoryRepository.save(previous);

                previous.setEffectiveTo(effectiveFrom);
                salaryHistoryRepository.saveAndFlush(previous);

            }
            EmployeeSalaryHistory salary = new EmployeeSalaryHistory();
            salary.setEmployee(employee);
            salary.setBasicSalary(request.getBasicSalary());
            salary.setEffectiveFrom(effectiveFrom);
            salary.setEffectiveTo(null);
            salary.setReason(request.getReason());
            salary.setCreatedBy(currentUser);

            EmployeeSalaryHistory saved = salaryHistoryRepository.save(salary);

            return mapToResponse(saved);

    }

    @Transactional(readOnly = true)
    public List<EmployeeSalaryResponse> getSalaryHistory(Long employeeId) {

        validateAdminAccess();

        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Employee not found"
                ));

        return salaryHistoryRepository
                .findAllByEmployee_IdOrderByEffectiveFromDesc(employee.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }
    @Transactional(readOnly = true)
    public EmployeeSalaryResponse getCurrentSalary(Long employeeId) {

        validateAdminAccess();

        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Employee not found"
                ));

        LocalDate today = LocalDate.now(
                java.time.ZoneId.of("Africa/Addis_Ababa")
        );

        List<EmployeeSalaryHistory> salaries =
                salaryHistoryRepository.findApplicableSalaryHistory(
                        employee.getId(),
                        today
                );

        if (salaries.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "No applicable salary found for this employee"
            );
        }

        return mapToResponse(salaries.getFirst());
    }
    private EmployeeSalaryResponse mapToResponse(EmployeeSalaryHistory salary){

        EmployeeSalaryResponse response = new EmployeeSalaryResponse();
        response.setId(salary.getId());
        response.setEmployeeId(salary.getEmployee().getId());
        response.setEmployeeNo(salary.getEmployee().getEmployeeNo());
        response.setEmployeeName(salary.getEmployee().getFullName());
        response.setBasicSalary(salary.getBasicSalary());
        response.setEffectiveFrom(salary.getEffectiveFrom());
        response.setEffectiveTo(salary.getEffectiveTo());
        response.setReason(salary.getReason());

        if (salary.getCreatedBy() != null){
            response.setCreatedByUsername(salary.getCreatedBy().getUsername());
        }
        response.setCreatedAt(salary.getCreatedAt());
        return response;
    }
}
