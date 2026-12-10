package com.emp.mng.overtime.service;

import com.emp.mng.overtime.dto.OvertimePolicyRequest;
import com.emp.mng.overtime.entity.OvertimeCategory;
import com.emp.mng.overtime.entity.OvertimePolicy;
import com.emp.mng.overtime.repository.OvertimeCategoryRepository;
import com.emp.mng.overtime.repository.OvertimePolicyRepository;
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
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class OvertimePolicyService {
    private final OvertimePolicyRepository overtimePolicyRepository;
    private final OvertimeCategoryRepository overtimeCategoryRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

    private User validateAdminAccess(){
//        String username = SecurityContextHolder.getContext()
//                .getAuthentication().getName();
//
//
//
//        User user = userRepository.findByUsername(username)
//                .orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));


        String username = SecurityContextHolder.getContext()
                .getAuthentication()
                .getName();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User account not found"));
        if (!Boolean.TRUE.equals(user.getActive())){
            throw  new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Inactive users cannot manage overtime policies"
            );
        }
        if (!userRoleRepository.existsByUser_IdAndRoleCode(user.getId(), "ADMIN")){
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,    "Only administrators can manage overtime policies"
            );
        }
        return  user;
    }

    private void validatePolicyRequest(OvertimePolicyRequest request){

        if (request.getEffectiveTo() != null && request.getEffectiveTo().isBefore(request.getEffectiveFrom())){
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Effective end date cannot be before effective start date"
            );


        }



        if (Boolean.TRUE.equals(request.getAllowFixedRate())){
            if (request.getFixedHourlyRate() == null || request.getFixedHourlyRate().compareTo(BigDecimal.ZERO) <=0 ){
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "A positive fixed hourly rate is required"
                );
            }
        }

        if (Boolean.TRUE.equals(request.getAllowSalaryBased())) {
            if (request.getMonthlyHoursDivisor() == null ||
                    request.getMonthlyHoursDivisor().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "A positive monthly hours divisor is required for salary-based calculation"
                );
            }
        }

        if (!Boolean.TRUE.equals(request.getAllowFixedRate()) &&
                !Boolean.TRUE.equals(request.getAllowSalaryBased()) &&
                !Boolean.TRUE.equals(request.getAllowCompensatory())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "At least one overtime compensation method must be enabled"
            );
        }

        if (Boolean.TRUE.equals(request.getAllowCompensatory()) &&
                request.getCompensatoryMultiplier().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A positive compensatory multiplier is required"
            );
        }


    }
    @Transactional
    public Long createPolicy(OvertimePolicyRequest request){
        User currentUser = validateAdminAccess();

        validatePolicyRequest(request);
        boolean overlapping;

        if (request.getEffectiveTo() == null) {
            overlapping = overtimePolicyRepository.existsOverlappingPolicyWithoutEndDate(
                    request.getEffectiveFrom(),
                    request.getOvertimeCategoryId()

            );
        } else {
            overlapping = overtimePolicyRepository.existsOverlappingPolicyWithEndDate(
                    request.getEffectiveFrom(),
                    request.getEffectiveTo(),
                    request.getOvertimeCategoryId()

            );
        }

        if (overlapping) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Another policy already exists  during the specified period"
            );
        }
        OvertimeCategory category = overtimeCategoryRepository.findById(request.getOvertimeCategoryId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Overtime category not found"
                ));

        if (!Boolean.TRUE.equals(category.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot create a policy for an inactive overtime category"
            );
        }
        OvertimePolicy policy = new OvertimePolicy();
        policy.setOvertimeCategory(category);
        policy.setEffectiveFrom(request.getEffectiveFrom());
        policy.setEffectiveTo(request.getEffectiveTo());
        policy.setAllowFixedRate(request.getAllowFixedRate());
        policy.setAllowSalaryBased(request.getAllowSalaryBased());
        policy.setFixedHourlyRate(request.getFixedHourlyRate());

        policy.setSalaryComponent(
                request.getSalaryComponent().trim().toUpperCase(Locale.ROOT)
        );
        policy.setMonthlyHoursDivisor(request.getMonthlyHoursDivisor());
        policy.setPaymentMultiplier(request.getPaymentMultiplier());
        policy.setCompensatoryMultiplier(request.getCompensatoryMultiplier());
        policy.setAllowCompensatory(request.getAllowCompensatory());
        policy.setPriority(request.getPriority());
        policy.setActive(true);
        policy.setCreatedBy(currentUser);

        return overtimePolicyRepository.save(policy).getId();
    }

    @Transactional
    public Long updatePolicy(Long policyId, OvertimePolicyRequest request) {

        validateAdminAccess();

        OvertimePolicy policy = overtimePolicyRepository.findById(policyId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Overtime policy not found"
                ));

        validatePolicyRequest(request);

        OvertimeCategory category = overtimeCategoryRepository
                .findById(request.getOvertimeCategoryId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Overtime category not found"
                ));

        if (!Boolean.TRUE.equals(category.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot assign an inactive overtime category"
            );
        }

        policy.setOvertimeCategory(category);
        policy.setEffectiveFrom(request.getEffectiveFrom());
        policy.setEffectiveTo(request.getEffectiveTo());
        policy.setAllowFixedRate(request.getAllowFixedRate());
        policy.setAllowSalaryBased(request.getAllowSalaryBased());
        policy.setFixedHourlyRate(request.getFixedHourlyRate());

        policy.setSalaryComponent(
                request.getSalaryComponent().trim().toUpperCase(Locale.ROOT)
        );

        policy.setMonthlyHoursDivisor(request.getMonthlyHoursDivisor());
        policy.setPaymentMultiplier(request.getPaymentMultiplier());
        policy.setCompensatoryMultiplier(request.getCompensatoryMultiplier());
        policy.setAllowCompensatory(request.getAllowCompensatory());
        policy.setPriority(request.getPriority());

        overtimePolicyRepository.save(policy);

        return policy.getId();
    }

    @Transactional
    public void updatePolicyStatus(Long policyId, boolean active) {

        validateAdminAccess();

        OvertimePolicy policy = overtimePolicyRepository.findById(policyId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Overtime policy not found"
                ));

        policy.setActive(active);

        overtimePolicyRepository.save(policy);
    }
    @Transactional(readOnly = true)
    public List<OvertimePolicy> getAllPolicies() {

        validateAdminAccess();

      return overtimePolicyRepository.findAllPolicies();
    }


}

