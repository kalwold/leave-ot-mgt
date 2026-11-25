package com.emp.mng.leave.service;

import com.emp.mng.leave.dto.LeavePolicyRequest;
import com.emp.mng.leave.dto.LeavePolicyResponse;
import com.emp.mng.leave.entity.LeavePolicy;
import com.emp.mng.leave.entity.LeaveType;
import com.emp.mng.leave.repository.LeavePolicyRepository;
import com.emp.mng.leave.repository.LeaveTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class LeavePolicyService {
    private final LeaveTypeRepository leaveTypeRepository;
    private final LeavePolicyRepository leavePolicyRepository;

    public LeavePolicyResponse createLeavePolicy(LeavePolicyRequest request){
        LeaveType leaveType = leaveTypeRepository.findById(request.getLeaveTypeId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND
               ,"Leave type not found" ));
        if (!Boolean.TRUE.equals(leaveType.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot create a policy for an inactive leave type"
            );
        }

        if (request.getEffectiveTo() != null
                && request.getEffectiveTo().isBefore(request.getEffectiveFrom())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Effective to date cannot be before effective from date"
            );
        }
        if (leavePolicyRepository.existsByLeaveType_IdAndEffectiveFrom(
                request.getLeaveTypeId(),
                request.getEffectiveFrom())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A policy for this leave type already exists with the same effective from date"
            );
        }
        validatePolicy(request, leaveType);
        LeavePolicy policy = new LeavePolicy();
        policy.setLeaveType(leaveType);
        policy.setEffectiveFrom(request.getEffectiveFrom());
        policy.setEffectiveTo(request.getEffectiveTo());
        policy.setPaid(request.getPaid());

        policy.setEntitlementDays(request.getEntitlementDays());
        policy.setMaxDaysPerRequest(request.getMaxDaysPerRequest());

        policy.setAccrualEnabled(request.getAccrualEnabled());
        policy.setAccrualFrequency(request.getAccrualFrequency());
        policy.setAccrualDay(request.getAccrualDay());
        policy.setAccrualStartRule(request.getAccrualStartRule());

        policy.setMaximumBalanceDays(request.getMaximumBalanceDays());
        policy.setCarryForwardDays(request.getCarryForwardDays());

        policy.setExpiryMonths(request.getExpiryMonths());
        policy.setCarryForwardExpiryMonths(request.getCarryForwardExpiryMonths());

        policy.setRequiresAttachment(request.getRequiresAttachment());
        policy.setRequiresHrVerification(request.getRequiresHrVerification());
        policy.setExcessReviewRequired(request.getExcessReviewRequired());

        policy.setApprovalMode(request.getApprovalMode().trim().toUpperCase());

        policy.setDesignatedApproverUserId(request.getDesignatedApproverUserId());

        policy.setEligibilityRules(request.getEligibilityRules().trim());

        policy.setActive(true);

        LeavePolicy savedPolicy = leavePolicyRepository.save(policy);

        return mapToResponse(savedPolicy);
    }
    private void validatePolicy(LeavePolicyRequest request, LeaveType leaveType) {

        if (Boolean.TRUE.equals(request.getAccrualEnabled())) {

            if (request.getAccrualFrequency() == null
                    || request.getAccrualDay() == null
                    || request.getAccrualStartRule() == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Accrual frequency, accrual day and accrual start rule are required when accrual is enabled"
                );
            }
        }

        if ("UNPAID".equalsIgnoreCase(leaveType.getCode())
                && Boolean.TRUE.equals(request.getPaid())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unpaid leave policy cannot be paid"
            );
        }

        if ("COMPENSATORY".equalsIgnoreCase(leaveType.getCode())
                && Boolean.TRUE.equals(request.getAccrualEnabled())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Compensatory leave balance is earned through overtime, not leave policy accrual"
            );
        }
    }
    private LeavePolicyResponse mapToResponse(LeavePolicy policy) {

        LeaveType leaveType = policy.getLeaveType();

        return new LeavePolicyResponse(
                policy.getId(),
                leaveType.getId(),
                leaveType.getCode(),
                leaveType.getName(),
                policy.getEffectiveFrom(),
                policy.getEffectiveTo(),
                policy.getPaid(),
                policy.getEntitlementDays(),
                policy.getMaxDaysPerRequest(),
                policy.getAccrualEnabled(),
                policy.getAccrualFrequency(),
                policy.getAccrualDay(),
                policy.getAccrualStartRule(),
                policy.getMaximumBalanceDays(),
                policy.getCarryForwardDays(),
                policy.getExpiryMonths(),
                policy.getCarryForwardExpiryMonths(),
                policy.getRequiresAttachment(),
                policy.getRequiresHrVerification(),
                policy.getExcessReviewRequired(),
                policy.getApprovalMode(),
                policy.getDesignatedApproverUserId(),
                policy.getEligibilityRules(),
                policy.getActive(),
                policy.getCreatedBy(),
                policy.getCreatedAt()
        );
    }
    public LeavePolicyResponse getLeavePolicyById(Long id) {

        LeavePolicy policy = leavePolicyRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Leave policy not found"
                ));

        return mapToResponse(policy);
    }

    public List<LeavePolicyResponse> getAllLeavePolicies() {

        return leavePolicyRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<LeavePolicyResponse> getActiveLeavePolicies() {

        return leavePolicyRepository.findAllByActiveTrue()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<LeavePolicyResponse> getLeavePoliciesByLeaveType(Long leaveTypeId) {

        if (!leaveTypeRepository.existsById(leaveTypeId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Leave type not found"
            );
        }

        return leavePolicyRepository.findAllByLeaveType_Id(leaveTypeId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public LeavePolicyResponse getActivePolicyByLeaveType(Long leaveTypeId) {

        LeavePolicy policy = leavePolicyRepository
                .findByLeaveType_IdAndActiveTrue(leaveTypeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No active policy found for this leave type"
                ));

        return mapToResponse(policy);
    }

    public LeavePolicyResponse updateLeavePolicy(Long id, LeavePolicyRequest request) {

        LeavePolicy policy = leavePolicyRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Leave policy not found"
                ));

        LeaveType leaveType = leaveTypeRepository.findById(request.getLeaveTypeId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Leave type not found"
                ));

        if (!Boolean.TRUE.equals(leaveType.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot assign a policy to an inactive leave type"
            );
        }

        if (request.getEffectiveTo() != null
                && request.getEffectiveTo().isBefore(request.getEffectiveFrom())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Effective to date cannot be before effective from date"
            );
        }

        boolean duplicateEffectiveDate = leavePolicyRepository
                .findAllByLeaveType_Id(request.getLeaveTypeId())
                .stream()
                .anyMatch(existing ->
                        !existing.getId().equals(id)
                                && existing.getEffectiveFrom().equals(request.getEffectiveFrom())
                );

        if (duplicateEffectiveDate) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A policy for this leave type already exists with the same effective from date"
            );
        }

        validatePolicy(request, leaveType);

        policy.setLeaveType(leaveType);
        policy.setEffectiveFrom(request.getEffectiveFrom());
        policy.setEffectiveTo(request.getEffectiveTo());
        policy.setPaid(request.getPaid());

        policy.setEntitlementDays(request.getEntitlementDays());
        policy.setMaxDaysPerRequest(request.getMaxDaysPerRequest());

        policy.setAccrualEnabled(request.getAccrualEnabled());
        policy.setAccrualFrequency(request.getAccrualFrequency());
        policy.setAccrualDay(request.getAccrualDay());
        policy.setAccrualStartRule(request.getAccrualStartRule());

        policy.setMaximumBalanceDays(request.getMaximumBalanceDays());
        policy.setCarryForwardDays(request.getCarryForwardDays());

        policy.setExpiryMonths(request.getExpiryMonths());
        policy.setCarryForwardExpiryMonths(request.getCarryForwardExpiryMonths());

        policy.setRequiresAttachment(request.getRequiresAttachment());
        policy.setRequiresHrVerification(request.getRequiresHrVerification());
        policy.setExcessReviewRequired(request.getExcessReviewRequired());

        policy.setApprovalMode(request.getApprovalMode().trim().toUpperCase());
        policy.setDesignatedApproverUserId(request.getDesignatedApproverUserId());
        policy.setEligibilityRules(request.getEligibilityRules().trim());

        LeavePolicy updatedPolicy = leavePolicyRepository.save(policy);

        return mapToResponse(updatedPolicy);
    }

    public LeavePolicyResponse updateLeavePolicyStatus(Long id, boolean active) {

        LeavePolicy policy = leavePolicyRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Leave policy not found"
                ));

        policy.setActive(active);

        LeavePolicy updatedPolicy = leavePolicyRepository.save(policy);

        return mapToResponse(updatedPolicy);
    }
}
