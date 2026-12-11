package com.emp.mng.overtime.service;

import com.emp.mng.overtime.dto.OvertimeApprovalRequest;
import com.emp.mng.overtime.dto.OvertimeRequestResponse;
import com.emp.mng.overtime.entity.*;
import com.emp.mng.overtime.repository.*;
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
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional
public class OvertimeApprovalService {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Africa/Addis_Ababa");

    private final OvertimeRequestRepository overtimeRequestRepository;
    private final OvertimeApprovalRepository overtimeApprovalRepository;
    private final OvertimeCategoryRepository overtimeCategoryRepository;
    private final OvertimePolicyRepository overtimePolicyRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final OvertimeCompensationService overtimeCompensationService;

    public Long approveOrReject(
            Long requestId,
            OvertimeApprovalRequest request
    ) {

        User currentUser = getAuthenticatedUser();

        List<String> roles =
                userRoleRepository.findAllByUser_Id(currentUser.getId())
                        .stream()
                        .map(userRole -> userRole.getRole().getRoleCode())
                        .toList();

        boolean isAdmin = roles.contains("ADMIN");
        boolean isManager = roles.contains("MANAGER");

        if (!isAdmin && !isManager) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only managers or administrators can review overtime requests"
            );
        }

        OvertimeRequest overtimeRequest =
               // overtimeRequestRepository.findById(requestId)
                overtimeRequestRepository.findByIdForUpdate(requestId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Overtime request not found"
                        ));

        // Managers can only review requests from their department.
        if (isManager && !isAdmin) {

            if (currentUser.getEmployee() == null
                    || currentUser.getEmployee().getDepartment() == null
                    || overtimeRequest.getEmployee().getDepartment() == null
                    || !currentUser.getEmployee().getDepartment().getId()
                    .equals(overtimeRequest.getEmployee()
                            .getDepartment().getId())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only review overtime requests from your department"
                );
            }
        }

        if (!"SUBMITTED".equals(overtimeRequest.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only submitted overtime requests can be reviewed"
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
                .trim().toUpperCase(Locale.ROOT);

        if (!decision.equals("APPROVED")
                && !decision.equals("REJECTED")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Decision must be APPROVED or REJECTED"
            );
        }

        BigDecimal verifiedHours = BigDecimal.ZERO;

        if ("APPROVED".equals(decision)) {

            if (request.getVerifiedStartAt() == null ||
                    request.getVerifiedEndAt() == null ||
                    !request.getVerifiedEndAt().isAfter(request.getVerifiedStartAt())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Valid verified start and end times are required"
                );
            }

            verifiedHours = BigDecimal.valueOf(
                    Duration.between(
                            request.getVerifiedStartAt(),
                            request.getVerifiedEndAt()
                    ).toMinutes()
            ).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        }

        OvertimePolicy selectedPolicy = null;
        String compensationMethod = null;
        String calculationMethod = null;

        if ("APPROVED".equals(decision)) {

            if (request.getCompensationMethod() == null
                    || request.getCompensationMethod().isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Compensation method is required"
                );
            }

            compensationMethod = request.getCompensationMethod()
                    .trim().toUpperCase(Locale.ROOT);

            if (!compensationMethod.equals("PAYMENT")
                    && !compensationMethod.equals("COMPENSATORY")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Compensation method must be PAYMENT or COMPENSATORY"
                );
            }

            OvertimeCategory category =
                    overtimeRequest.getOvertimeCategory();
//            OvertimeCategory category =
//                    overtimeCategoryRepository
//                            .findByCodeAndActiveTrue(
//                                    overtimeRequest.getOvertimeType()
//                            )
//                            .orElseThrow(() -> new ResponseStatusException(
//                                    HttpStatus.BAD_REQUEST,
//                                    "Overtime category is inactive or not found"
//                            ));

            List<OvertimePolicy> policies =
                    overtimePolicyRepository.findApplicablePolicies(
                            category.getId(),
                            overtimeRequest.getWorkDate()
                    );



            if (compensationMethod.equals("PAYMENT")) {

                if (request.getCalculationMethod() == null
                        || request.getCalculationMethod().isBlank()) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Calculation method is required for payment"
                    );
                }

                calculationMethod = request.getCalculationMethod()
                        .trim().toUpperCase(Locale.ROOT);

                if (!calculationMethod.equals("FIXED_RATE")
                        && !calculationMethod.equals("SALARY_BASED")) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Calculation method must be FIXED_RATE or SALARY_BASED"
                    );
                }

                String selectedCalculationMethod = calculationMethod;

                selectedPolicy = policies.stream()
                        .filter(policy ->
                                selectedCalculationMethod.equals("FIXED_RATE")
                                        ? Boolean.TRUE.equals(policy.getAllowFixedRate())
                                        && policy.getFixedHourlyRate() != null
                                        && policy.getFixedHourlyRate()
                                        .compareTo(BigDecimal.ZERO) > 0
                                        : Boolean.TRUE.equals(policy.getAllowSalaryBased())
                        )
                        .findFirst()
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "No applicable overtime policy allows the selected payment calculation method"
                        ));

            } else {

                selectedPolicy = policies.stream()
                        .filter(policy ->
                                        Boolean.TRUE.equals(policy.getAllowCompensatory()) &&
                                policy.getCompensatoryMultiplier() != null
                                        && policy.getCompensatoryMultiplier()
                                        .compareTo(BigDecimal.ZERO) > 0
                        )
                        .findFirst()
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "No applicable overtime policy supports compensatory time"
                        ));
            }

            if (verifiedHours.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Verified overtime hours must be greater than zero"
                );
            }
        }

        OvertimeApproval approval = new OvertimeApproval();
        approval.setOvertimeRequest(overtimeRequest);
        approval.setDecision(decision);
        approval.setComments(request.getComments());
        approval.setApprover(currentUser);
        approval.setVerifiedHours(verifiedHours);
        if ("APPROVED".equals(decision)) {
            approval.setVerifiedStartAt(request.getVerifiedStartAt());
            approval.setVerifiedEndAt(request.getVerifiedEndAt());

            approval.setCompensationMethod(compensationMethod);
            approval.setCalculationMethod(calculationMethod);
        }

        OvertimeApproval savedApproval =
                overtimeApprovalRepository.save(approval);
        if ("APPROVED".equals(decision)) {

            overtimeCompensationService.createCompensation(
                    overtimeRequest,
                    savedApproval,
                    selectedPolicy
            );
        }
        overtimeRequest.setActualStartAt(request.getVerifiedStartAt());
        overtimeRequest.setActualEndAt(request.getVerifiedEndAt());
        overtimeRequest.setVerifiedHours(verifiedHours);
        overtimeRequest.setStatus(decision);
        overtimeRequest.setCompletedAt(
                OffsetDateTime.now(BUSINESS_ZONE)
        );

        overtimeRequestRepository.save(overtimeRequest);

        return savedApproval.getId();
    }



    private User getAuthenticatedUser() {

        String username =
                SecurityContextHolder.getContext()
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
}