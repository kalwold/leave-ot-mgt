package com.emp.mng.overtime.controller;

import com.emp.mng.overtime.dto.OvertimePolicyRequest;
import com.emp.mng.overtime.entity.OvertimePolicy;
import com.emp.mng.overtime.service.OvertimePolicyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/overtime-policies")
@RequiredArgsConstructor
public class OvertimePolicyController {

    private final OvertimePolicyService overtimePolicyService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Long createPolicy(@Valid @RequestBody OvertimePolicyRequest request)
    {
        return overtimePolicyService.createPolicy(request);
    }

    @PutMapping("/{policyId}")
    public Long updatePolicy(@PathVariable Long policyId, @Valid @RequestBody OvertimePolicyRequest request){
      return   overtimePolicyService.updatePolicy(policyId, request);
    }

    @PatchMapping("/{policyId}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updatePolicyStatus(
            @PathVariable Long policyId,
            @RequestParam boolean active) {

        overtimePolicyService.updatePolicyStatus(policyId, active);
    }

    @GetMapping
    public List<OvertimePolicy> getAllPolicies() {
        return overtimePolicyService.getAllPolicies();
    }
}
























