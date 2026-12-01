package com.emp.mng.leave.service;

import com.emp.mng.leave.entity.LeaveTransaction;
import com.emp.mng.leave.repository.LeaveTransactionAllocationRepository;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaveExpiryService {
    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Africa/Addis_Ababa");

    private final LeaveTransactionRepository leaveTransactionRepository;
    private final LeaveTransactionAllocationRepository allocationRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

    private User getAuthenticatedAdmin() {

        String username =
                SecurityContextHolder.getContext()
                        .getAuthentication()
                        .getName();

        User currentUser = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User account not found"
                ));

        if (!Boolean.TRUE.equals(currentUser.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User account is not active"
            );
        }

        List<String> roles =
                userRoleRepository.findAllByUser_Id(currentUser.getId())
                        .stream()
                        .map(userRole -> userRole.getRole().getRoleCode())
                        .toList();

        if (!roles.contains("ADMIN")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only administrators can process leave expiry"
            );
        }

        return currentUser;
    }
    @Transactional
    public int processExpiredLeaveAllocations() {
        User currentUser = getAuthenticatedAdmin();
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        List<LeaveTransaction> expiredAllocations = leaveTransactionRepository.findExpiredAccrualsForUpdate(today);

        int processedCount = 0;
        for (LeaveTransaction accrual : expiredAllocations){
            boolean alreadyProccessed = leaveTransactionRepository.existsByLeaveRequest_IdAndTransactionType(
                    accrual.getId(),
                    "EXPIRY"
            );
            if (alreadyProccessed){
                continue;
            }
            BigDecimal alreadyAllocated = allocationRepository.sumAllocatedDaysByAccrualTransactionId(
                    accrual.getId()
            );
            if (alreadyAllocated == null) {
                alreadyAllocated = BigDecimal.ZERO;
            }
            BigDecimal unusedDays =
                    accrual.getQuantity().subtract(alreadyAllocated);

            if (unusedDays.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalStateException(
                        "Allocated days exceed accrual quantity for transaction "
                                + accrual.getId()
                );
            }

            // Fully consumed allocations have nothing to expire.
            if (unusedDays.compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }
            LeaveTransaction expiry = new LeaveTransaction();

            expiry.setEmployee(accrual.getEmployee());
            expiry.setLeaveType(accrual.getLeaveType());
            expiry.setPolicy(accrual.getPolicy());
            expiry.setTransactionType("EXPIRY");
            expiry.setQuantity(unusedDays);

            // Record the effective date when the entitlement expired.
            expiry.setTransactionDate(
                    accrual.getExpiresOn().plusDays(1)
            );

            expiry.setSourceTransaction(accrual);
            expiry.setCreatedBy(currentUser);
            expiry.setDescription(
                    "Automatic expiry of unused leave from accrual transaction #"
                            + accrual.getId()
            );

            leaveTransactionRepository.save(expiry);

            processedCount++;
        }
        return processedCount;
    }

}
