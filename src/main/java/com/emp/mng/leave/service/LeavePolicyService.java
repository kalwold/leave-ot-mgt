package com.emp.mng.leave.service;

import com.emp.mng.leave.dto.LeavePolicyRequest;
import com.emp.mng.leave.dto.LeavePolicyResponse;
import com.emp.mng.leave.entity.LeavePolicy;
import com.emp.mng.leave.entity.LeaveType;
import com.emp.mng.leave.repository.LeavePolicyRepository;
import com.emp.mng.leave.repository.LeaveTypeRepository;
import com.emp.mng.user.entity.User;
import com.emp.mng.user.entity.UserRole;
import com.emp.mng.user.repository.UserRepository;
import com.emp.mng.user.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class LeavePolicyService {
    private final LeaveTypeRepository leaveTypeRepository;
    private final LeavePolicyRepository leavePolicyRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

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
//        boolean overlapping = leavePolicyRepository.existsOverlappingPolicy(
//                request.getLeaveTypeId(),
//                request.getEffectiveFrom(),
//                request.getEffectiveTo(),
//                null
//        );
//
//        if (overlapping) {
//            throw new ResponseStatusException(
//                    HttpStatus.CONFLICT,
//                    "Another policy already exists for this leave type during the specified period"
//            );
//
//        }
        boolean overlapping;

        if (request.getEffectiveTo() == null) {
            overlapping = leavePolicyRepository.existsOverlappingPolicyWithoutEndDate(
                    request.getLeaveTypeId(),
                    request.getEffectiveFrom(),
                    -1L
            );
        } else {
            overlapping = leavePolicyRepository.existsOverlappingPolicyWithEndDate(
                    request.getLeaveTypeId(),
                    request.getEffectiveFrom(),
                    request.getEffectiveTo(),
                    -1L
            );
        }

        if (overlapping) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Another policy already exists for this leave type during the specified period"
            );
        }
        validatePolicy(request, leaveType);
        validateDesignatedApprover(request, leaveType);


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
            if (request.getAccrualDay() < 1 || request.getAccrualDay() > 31) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Accrual day must be between 1 and 31"
                );
            }
            if (!"MONTHLY".equalsIgnoreCase(request.getAccrualFrequency())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Only MONTHLY accrual frequency is currently supported"
                );
            }

            if (!"NEXT_ACCRUAL_DATE".equalsIgnoreCase(request.getAccrualStartRule())) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Only NEXT_ACCRUAL_DATE accrual start rule is currently supported"
                );
            }


        }

        if (Boolean.TRUE.equals(request.getAccrualEnabled())
                && request.getEntitlementDays() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Entitlement days are required when accrual is enabled"
            );
        }

        if (request.getMaximumBalanceDays() != null
                && request.getEntitlementDays() != null
                && request.getMaximumBalanceDays().compareTo(request.getEntitlementDays()) < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Maximum balance cannot be less than the annual entitlement"
            );
        }
        if (request.getEffectiveTo() != null
                && request.getEffectiveFrom().isAfter(request.getEffectiveTo()))
                 {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Effective to can not be before Effective From"
            );
        }
        if (request.getCarryForwardDays() != null
                && request.getCarryForwardDays().compareTo(BigDecimal.ZERO) > 0
                && request.getCarryForwardExpiryMonths() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Carry-forward expiry months are required when carry-forward days are configured"
            );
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

//        if (!"MANAGER".equalsIgnoreCase(request.getApprovalMode())
//                && !"ADMIN".equalsIgnoreCase(request.getApprovalMode())
//                && !"DESIGNATED".equalsIgnoreCase(request.getApprovalMode())) {
//
//            throw new ResponseStatusException(
//                    HttpStatus.BAD_REQUEST,
//                    "Approval mode must be MANAGER, ADMIN or DESIGNATED"
//            );
//        }

        if (!"MANAGER".equalsIgnoreCase(request.getApprovalMode())
                && !"ADMIN".equalsIgnoreCase(request.getApprovalMode())
                && !"SINGLE_DESIGNATED".equalsIgnoreCase(request.getApprovalMode())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Approval mode must be MANAGER, ADMIN or SINGLE_DESIGNATED"
            );
        }

        if ("SINGLE_DESIGNATED".equalsIgnoreCase(request.getApprovalMode())
                && request.getDesignatedApproverUserId() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Designated approver user ID is required for SINGLE_DESIGNATED approval mode"
            );
        }
    }
    private void validateDesignatedApprover(LeavePolicyRequest request, LeaveType leaveType) {

        if (!"SINGLE_DESIGNATED".equalsIgnoreCase(request.getApprovalMode())) {
            return;
        }

        Long approverId = request.getDesignatedApproverUserId();

        User approver = userRepository.findById(approverId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Designated approver user does not exist"
                ));

        if (!Boolean.TRUE.equals(approver.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Designated approver account is inactive"
            );
        }

        if ("UNPAID".equalsIgnoreCase(leaveType.getCode())) {

            List<UserRole> userRoles = userRoleRepository.findAllByUser_Id(approverId);

            boolean isManager = userRoles.stream()
                    .anyMatch(userRole ->
                            "MANAGER".equalsIgnoreCase(userRole.getRole().getRoleCode())
                    );

            if (!isManager) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Designated approver for unpaid leave must have the MANAGER role"
                );
            }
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

//        boolean duplicateEffectiveDate = leavePolicyRepository
//                .findAllByLeaveType_Id(request.getLeaveTypeId())
//                .stream()
//                .anyMatch(existing ->
//                        !existing.getId().equals(id)
//                                && existing.getEffectiveFrom().equals(request.getEffectiveFrom())
//                );
//
//        if (duplicateEffectiveDate) {
//            throw new ResponseStatusException(
//                    HttpStatus.CONFLICT,
//                    "A policy for this leave type already exists with the same effective from date"
//            );
//        }

        boolean overlapping;

        if (request.getEffectiveTo() == null) {
            overlapping = leavePolicyRepository.existsOverlappingPolicyWithoutEndDate(
                    request.getLeaveTypeId(),
                    request.getEffectiveFrom(),
                    id
            );
        } else {
            overlapping = leavePolicyRepository.existsOverlappingPolicyWithEndDate(
                    request.getLeaveTypeId(),
                    request.getEffectiveFrom(),
                    request.getEffectiveTo(),
                    id
            );
        }

        if (overlapping) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Another policy already exists for this leave type during the specified period"
            );
        }

        validatePolicy(request, leaveType);
        validateDesignatedApprover(request, leaveType);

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
