
package com.emp.mng.leave.service;

import com.emp.mng.leave.entity.LeaveRequest;
import com.emp.mng.leave.entity.LeaveTransaction;
import com.emp.mng.leave.entity.LeaveTransactionAllocation;
import com.emp.mng.leave.repository.LeaveTransactionAllocationRepository;
import com.emp.mng.leave.repository.LeaveTransactionRepository;
import com.emp.mng.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaveUsageService {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Africa/Addis_Ababa");

    private final LeaveTransactionRepository leaveTransactionRepository;
    private final LeaveTransactionAllocationRepository allocationRepository;

    // =========================================================
    // 1. GENERAL LEAVE BALANCE DEDUCTION
    // Supports DAYS and HOURS.
    // =========================================================

    @Transactional
    public void deductLeaveBalance(
            LeaveRequest leaveRequest,
            BigDecimal approvedQuantity,
            LocalDate approvedStartDate,
            User createdBy
    ) {

        String balanceUnit =
                leaveRequest.getLeaveType().getBalanceUnit();

        if (!"DAYS".equalsIgnoreCase(balanceUnit)
                && !"HOURS".equalsIgnoreCase(balanceUnit)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This leave type does not support balance deduction"
            );
        }

        if (approvedQuantity == null
                || approvedQuantity.compareTo(BigDecimal.ZERO) <= 0
                || approvedStartDate == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid approved leave quantity or start date"
            );
        }

        // Prevent duplicate deduction.
        boolean alreadyProcessed =
                leaveTransactionRepository
                        .existsByLeaveRequest_IdAndTransactionType(
                                leaveRequest.getId(),
                                "USAGE"
                        );

        if (alreadyProcessed) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Leave usage has already been recorded for this request"
            );
        }

        LocalDate postingDate = LocalDate.now(BUSINESS_ZONE);

        LocalDate cutoffDate =
                approvedStartDate.isBefore(postingDate)
                        ? approvedStartDate
                        : postingDate;

        // Retrieve eligible allocations in FEFO order and lock them.
        List<LeaveTransaction> eligibleTransactions =
                leaveTransactionRepository.findEligibleAccrualsForUpdate(
                        leaveRequest.getEmployee().getId(),
                        leaveRequest.getLeaveType().getId(),
                        cutoffDate,
                        approvedStartDate
                );

        BigDecimal remainingQuantity = approvedQuantity;

        List<AllocationPlan> allocationPlans = new ArrayList<>();

        for (LeaveTransaction accrual : eligibleTransactions) {

            BigDecimal alreadyAllocated =
                    allocationRepository
                            .sumAllocatedDaysByAccrualTransactionId(
                                    accrual.getId()
                            );

            if (alreadyAllocated == null) {
                alreadyAllocated = BigDecimal.ZERO;
            }

            BigDecimal availableQuantity =
                    accrual.getQuantity().subtract(alreadyAllocated);

            if (availableQuantity.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            BigDecimal quantityToAllocate =
                    availableQuantity.min(remainingQuantity);

            allocationPlans.add(
                    new AllocationPlan(accrual, quantityToAllocate)
            );

            remainingQuantity =
                    remainingQuantity.subtract(quantityToAllocate);

            if (remainingQuantity.compareTo(BigDecimal.ZERO) == 0) {
                break;
            }
        }

        // Never create a partial deduction when balance is insufficient.
        if (remainingQuantity.compareTo(BigDecimal.ZERO) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Insufficient available leave balance. Missing quantity: "
                            + remainingQuantity + " " + balanceUnit
            );
        }

        // Create usage transaction.
        LeaveTransaction usageTransaction = new LeaveTransaction();

        usageTransaction.setEmployee(leaveRequest.getEmployee());
        usageTransaction.setLeaveType(leaveRequest.getLeaveType());
        usageTransaction.setLeaveRequest(leaveRequest);
        usageTransaction.setPolicy(leaveRequest.getPolicy());
        usageTransaction.setTransactionType("USAGE");
        usageTransaction.setQuantity(approvedQuantity);
        usageTransaction.setTransactionDate(postingDate);

        usageTransaction.setDescription(
                leaveRequest.getLeaveType().getCode()
                        + " leave usage for approved request #"
                        + leaveRequest.getId()
        );

        usageTransaction.setCreatedBy(createdBy);

        LeaveTransaction savedUsage =
                leaveTransactionRepository.save(usageTransaction);

        // Save FEFO allocation records.
        List<LeaveTransactionAllocation> allocations =
                new ArrayList<>();

        for (AllocationPlan plan : allocationPlans) {

            LeaveTransactionAllocation allocation =
                    new LeaveTransactionAllocation();

            allocation.setUsageTransaction(savedUsage);

            allocation.setAccrualTransaction(
                    plan.accrualTransaction()
            );

            allocation.setAllocatedDays(plan.quantity());

            allocations.add(allocation);
        }

        allocationRepository.saveAll(allocations);
    }

    // =========================================================
    // 2. BACKWARD-COMPATIBLE ANNUAL LEAVE METHOD
    // =========================================================

    @Transactional
    public void deductAnnualLeave(
            LeaveRequest leaveRequest,
            BigDecimal approvedDays,
            LocalDate approvedStartDate,
            User createdBy
    ) {

        deductLeaveBalance(
                leaveRequest,
                approvedDays,
                approvedStartDate,
                createdBy
        );
    }

    // =========================================================
    // 3. GENERAL LEAVE USAGE REVERSAL
    // Supports DAYS and HOURS.
    // =========================================================

    @Transactional
    public void reverseLeaveUsage(
            Long leaveRequestId,
            User reversedBy,
            String reason
    ) {

        LeaveTransaction usage =
                leaveTransactionRepository
                        .findByLeaveRequest_IdAndTransactionType(
                                leaveRequestId,
                                "USAGE"
                        )
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Leave usage transaction not found"
                        ));

        if (usage.getQuantity() == null
                || usage.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invalid original leave usage quantity"
            );
        }

        // Prevent duplicate reversal.
        boolean alreadyReversed =
                leaveTransactionRepository
                        .existsBySourceTransaction_IdAndTransactionType(
                                usage.getId(),
                                "REVERSAL"
                        );

        if (alreadyReversed) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This leave usage has already been reversed"
            );
        }

        List<LeaveTransactionAllocation> originalAllocations =
                allocationRepository.findAllByUsageTransaction_Id(
                        usage.getId()
                );

        if (originalAllocations.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Original FEFO allocation records were not found"
            );
        }

        // Create reversal transaction.
        LeaveTransaction reversal = new LeaveTransaction();

        reversal.setEmployee(usage.getEmployee());
        reversal.setLeaveType(usage.getLeaveType());
        reversal.setLeaveRequest(usage.getLeaveRequest());
        reversal.setPolicy(usage.getPolicy());
        reversal.setTransactionType("REVERSAL");
        reversal.setQuantity(usage.getQuantity());
        reversal.setTransactionDate(LocalDate.now(BUSINESS_ZONE));
        reversal.setSourceTransaction(usage);
        reversal.setCreatedBy(reversedBy);

        reversal.setDescription(
                reason == null || reason.isBlank()
                        ? "Reversal of leave usage #"
                        + usage.getId()
                        : reason.trim()
        );

        LeaveTransaction savedReversal =
                leaveTransactionRepository.save(reversal);

        // Restore original FEFO allocations.
        List<LeaveTransactionAllocation> reversalAllocations =
                new ArrayList<>();

        for (LeaveTransactionAllocation original : originalAllocations) {

            LeaveTransactionAllocation allocation =
                    new LeaveTransactionAllocation();

            allocation.setUsageTransaction(savedReversal);

            allocation.setAccrualTransaction(
                    original.getAccrualTransaction()
            );

            allocation.setAllocatedDays(
                    original.getAllocatedDays()
            );

            reversalAllocations.add(allocation);
        }

        allocationRepository.saveAll(reversalAllocations);
    }

    // Backward-compatible method for existing cancellation code.
    @Transactional
    public void reverseAnnualLeaveUsage(
            Long leaveRequestId,
            User reversedBy,
            String reason
    ) {

        reverseLeaveUsage(
                leaveRequestId,
                reversedBy,
                reason
        );
    }

    // =========================================================
    // 4. FEFO ALLOCATION PLAN
    // =========================================================

    private record AllocationPlan(
            LeaveTransaction accrualTransaction,
            BigDecimal quantity
    ) {
    }
}




//package com.emp.mng.leave.service;
//
//import com.emp.mng.leave.entity.LeaveRequest;
//import com.emp.mng.leave.entity.LeaveTransaction;
//import com.emp.mng.leave.entity.LeaveTransactionAllocation;
//import com.emp.mng.leave.repository.LeaveTransactionAllocationRepository;
//import com.emp.mng.leave.repository.LeaveTransactionRepository;
//import com.emp.mng.user.entity.User;
//import lombok.RequiredArgsConstructor;
//import org.springframework.http.HttpStatus;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Transactional;
//import org.springframework.web.server.ResponseStatusException;
//
//import java.math.BigDecimal;
//import java.time.LocalDate;
//import java.time.ZoneId;
//import java.util.ArrayList;
//import java.util.Comparator;
//import java.util.List;
//
//@Service
//@RequiredArgsConstructor
//public class LeaveUsageService {
//
//    private static final ZoneId BUSINESS_ZONE =
//            ZoneId.of("Africa/Addis_Ababa");
//
//    private final LeaveTransactionRepository leaveTransactionRepository;
//    private final LeaveTransactionAllocationRepository allocationRepository;
//
//
//    @Transactional
//    public void deductAnnualLeave(
//            LeaveRequest leaveRequest,
//            BigDecimal approvedDays,
//            LocalDate approvedStartDate,
//            User createdBy
//    ) {
//
//        if (!"ANNUAL".equalsIgnoreCase(
//                leaveRequest.getLeaveType().getCode())) {
//            return;
//        }
//
//        if (approvedDays == null
//                || approvedDays.compareTo(BigDecimal.ZERO) <= 0
//                || approvedStartDate == null) {
//            throw new ResponseStatusException(
//                    HttpStatus.BAD_REQUEST,
//                    "Invalid approved annual leave details"
//            );
//        }
//
//        // Prevent the same request from being deducted twice.
//        boolean alreadyProcessed =
//                leaveTransactionRepository
//                        .existsByLeaveRequest_IdAndTransactionType(
//                                leaveRequest.getId(),
//                                "USAGE"
//                        );
//
//        if (alreadyProcessed) {
//            throw new ResponseStatusException(
//                    HttpStatus.CONFLICT,
//                    "Leave usage has already been recorded for this request"
//            );
//        }
//
//        LocalDate postingDate = LocalDate.now(BUSINESS_ZONE);
//
//        LocalDate cutoffDate =
//                approvedStartDate.isBefore(postingDate)
//                        ? approvedStartDate
//                        : postingDate;
//
//        // Retrieve eligible accruals in FEFO order and lock them.
//        List<LeaveTransaction> eligibleTransactions =
//                leaveTransactionRepository.findEligibleAccrualsForUpdate(
//                        leaveRequest.getEmployee().getId(),
//                        leaveRequest.getLeaveType().getId(),
//                        cutoffDate,
//                        approvedStartDate
//                );
//
//        BigDecimal remainingDays = approvedDays;
//
//        List<AllocationPlan> allocationPlans = new ArrayList<>();
//
//        for (LeaveTransaction accrual : eligibleTransactions) {
//
//            BigDecimal alreadyAllocated =
//                    allocationRepository
//                            .sumAllocatedDaysByAccrualTransactionId(
//                                    accrual.getId()
//                            );
//
//            if (alreadyAllocated == null) {
//                alreadyAllocated = BigDecimal.ZERO;
//            }
//
//            BigDecimal availableDays =
//                    accrual.getQuantity().subtract(alreadyAllocated);
//
//            if (availableDays.compareTo(BigDecimal.ZERO) <= 0) {
//                continue;
//            }
//
//            BigDecimal daysToAllocate =
//                    availableDays.min(remainingDays);
//
//            allocationPlans.add(
//                    new AllocationPlan(accrual, daysToAllocate)
//            );
//
//            remainingDays = remainingDays.subtract(daysToAllocate);
//
//            if (remainingDays.compareTo(BigDecimal.ZERO) == 0) {
//                break;
//            }
//        }
//
//        // Do not create a partial deduction.
//        if (remainingDays.compareTo(BigDecimal.ZERO) > 0) {
//            throw new ResponseStatusException(
//                    HttpStatus.CONFLICT,
//                    "Insufficient available annual leave balance"
//            );
//        }
//
//        // Create the usage transaction.
//        LeaveTransaction usageTransaction = new LeaveTransaction();
//
//        usageTransaction.setEmployee(leaveRequest.getEmployee());
//        usageTransaction.setLeaveType(leaveRequest.getLeaveType());
//        usageTransaction.setLeaveRequest(leaveRequest);
//        usageTransaction.setPolicy(leaveRequest.getPolicy());
//        usageTransaction.setTransactionType("USAGE");
//        usageTransaction.setQuantity(approvedDays);
//        usageTransaction.setTransactionDate(postingDate);
//        usageTransaction.setDescription(
//                "Annual leave usage for approved request #"
//                        + leaveRequest.getId()
//        );
//        usageTransaction.setCreatedBy(createdBy);
//
//        LeaveTransaction savedUsage =
//                leaveTransactionRepository.save(usageTransaction);
//
//        // Save the individual FEFO allocation records.
//        List<LeaveTransactionAllocation> allocations =
//                new ArrayList<>();
//
//        for (AllocationPlan plan : allocationPlans) {
//
//            LeaveTransactionAllocation allocation =
//                    new LeaveTransactionAllocation();
//
//            allocation.setUsageTransaction(savedUsage);
//            allocation.setAccrualTransaction(
//                    plan.accrualTransaction()
//            );
//            allocation.setAllocatedDays(plan.days());
//
//            allocations.add(allocation);
//        }
//
//        allocationRepository.saveAll(allocations);
//    }
//    @Transactional
//    public void reverseAnnualLeaveUsage(   Long leaveRequestId,
//                                           User reversedBy,
//                                           String reason){
// LeaveTransaction usage = leaveTransactionRepository.findByLeaveRequest_IdAndTransactionType(
//         leaveRequestId, "USAGE"
// ).orElseThrow(
//         ()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Annual leave usage transaction not found")
// );
// if (!"ANNUAL".equalsIgnoreCase(usage.getLeaveType().getCode())){
//     throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"This operation supports Annual Leave only");
// }
//
//        boolean alreadyReversed =
//                leaveTransactionRepository
//                        .existsBySourceTransaction_IdAndTransactionType(
//                                usage.getId(),
//                                "REVERSAL"
//                        );
//        if (alreadyReversed) {
//            throw new ResponseStatusException(
//                    HttpStatus.CONFLICT,
//                    "This leave usage has already been reversed"
//            );
//        }
//
//        List<LeaveTransactionAllocation> originalAllocations =
//                allocationRepository.findAllByUsageTransaction_Id(
//                        usage.getId()
//                );
//        if (originalAllocations.isEmpty()) {
//            throw new ResponseStatusException(
//                    HttpStatus.CONFLICT,
//                    "Original FEFO allocation records were not found"
//            );
//        }
//
//        LeaveTransaction reversal = new LeaveTransaction();
//
//        reversal.setEmployee(usage.getEmployee());
//        reversal.setLeaveType(usage.getLeaveType());
//        reversal.setLeaveRequest(usage.getLeaveRequest());
//        reversal.setPolicy(usage.getPolicy());
//        reversal.setTransactionType("REVERSAL");
//        reversal.setQuantity(usage.getQuantity());
//        reversal.setTransactionDate(LocalDate.now(BUSINESS_ZONE));
//        reversal.setSourceTransaction(usage);
//        reversal.setCreatedBy(reversedBy);
//        reversal.setDescription(
//                reason == null || reason.isBlank()
//                        ? "Reversal of annual leave usage #"
//                        + usage.getId()
//                        : reason.trim()
//        );
//        LeaveTransaction savedReversal =
//                leaveTransactionRepository.save(reversal);
//
//        // Release the original FEFO allocations.
//        List<LeaveTransactionAllocation> reversalAllocations =
//                new ArrayList<>();
//
//        for (LeaveTransactionAllocation original : originalAllocations) {
//
//            LeaveTransactionAllocation allocation =
//                    new LeaveTransactionAllocation();
//
//            allocation.setUsageTransaction(savedReversal);
//            allocation.setAccrualTransaction(
//                    original.getAccrualTransaction()
//            );
//            allocation.setAllocatedDays(original.getAllocatedDays());
//
//            reversalAllocations.add(allocation);
//        }
//
//        allocationRepository.saveAll(reversalAllocations);
//    }
////    @Transactional
////    public void deductAnnualLeave(
////            LeaveRequest leaveRequest,
////            BigDecimal approvedDays,
////            LocalDate approvedStartDate,
////            User createdBy
////    ) {
////
////        if (!"ANNUAL".equalsIgnoreCase(
////                leaveRequest.getLeaveType().getCode())) {
////            return;
////        }
////
////        if (approvedDays == null
////                || approvedDays.compareTo(BigDecimal.ZERO) <= 0
////                || approvedStartDate == null) {
////            throw new ResponseStatusException(
////                    HttpStatus.BAD_REQUEST,
////                    "Invalid approved annual leave details"
////            );
////        }
////
////        LocalDate postingDate = LocalDate.now(BUSINESS_ZONE);
////
////        // Only use leave already accrued by the approval date
////        // and available by the approved leave start date.
////        LocalDate accrualCutoffDate =
////                approvedStartDate.isBefore(postingDate)
////                        ? approvedStartDate
////                        : postingDate;
////
////        List<LeaveTransaction> accrualTransactions =
////                leaveTransactionRepository
////                        .findAllByEmployee_IdAndLeaveType_IdAndTransactionDateLessThanEqualOrderByTransactionDateAscIdAsc(
////                                leaveRequest.getEmployee().getId(),
////                                leaveRequest.getLeaveType().getId(),
////                                accrualCutoffDate
////                        );
////
////        // FEFO: earliest expiry first; transactions without expiry last.
////        List<LeaveTransaction> eligibleTransactions =
////                accrualTransactions.stream()
////                        .filter(transaction ->
////                                "ACCRUAL".equals(transaction.getTransactionType())
////                                        || "CARRY_FORWARD_IN".equals(
////                                        transaction.getTransactionType()))
////                        .filter(transaction ->
////                                transaction.getExpiresOn() == null
////                                        || !transaction.getExpiresOn()
////                                        .isBefore(approvedStartDate))
////                        .sorted(
////                                Comparator.comparing(
////                                        LeaveTransaction::getExpiresOn,
////                                        Comparator.nullsLast(
////                                                Comparator.naturalOrder())
////                                ).thenComparing(
////                                        LeaveTransaction::getTransactionDate
////                                ).thenComparing(
////                                        LeaveTransaction::getId
////                                )
////                        )
////                        .toList();
////
////        BigDecimal remainingDays = approvedDays;
////
////        List<AllocationPlan> allocationPlans = new ArrayList<>();
////
////        for (LeaveTransaction accrual : eligibleTransactions) {
////
////            BigDecimal alreadyAllocated =
////                    allocationRepository
////                            .sumAllocatedDaysByAccrualTransactionId(
////                                    accrual.getId()
////                            );
////
////            if (alreadyAllocated == null) {
////                alreadyAllocated = BigDecimal.ZERO;
////            }
////
////            BigDecimal availableDays =
////                    accrual.getQuantity().subtract(alreadyAllocated);
////
////            if (availableDays.compareTo(BigDecimal.ZERO) <= 0) {
////                continue;
////            }
////
////            BigDecimal daysToAllocate =
////                    availableDays.min(remainingDays);
////
////            allocationPlans.add(
////                    new AllocationPlan(accrual, daysToAllocate)
////            );
////
////            remainingDays = remainingDays.subtract(daysToAllocate);
////
////            if (remainingDays.compareTo(BigDecimal.ZERO) == 0) {
////                break;
////            }
////        }
////
////        if (remainingDays.compareTo(BigDecimal.ZERO) > 0) {
////            throw new ResponseStatusException(
////                    HttpStatus.CONFLICT,
////                    "Insufficient available annual leave balance"
////            );
////        }
////
////        // Create the usage transaction.
////        LeaveTransaction usageTransaction = new LeaveTransaction();
////
////        usageTransaction.setEmployee(leaveRequest.getEmployee());
////        usageTransaction.setLeaveType(leaveRequest.getLeaveType());
////        usageTransaction.setLeaveRequest(leaveRequest);
////        usageTransaction.setPolicy(leaveRequest.getPolicy());
////        usageTransaction.setTransactionType("USAGE");
////        usageTransaction.setQuantity(approvedDays);
////        usageTransaction.setTransactionDate(postingDate);
////        usageTransaction.setDescription(
////                "Annual leave usage for approved request #"
////                        + leaveRequest.getId()
////        );
////        usageTransaction.setCreatedBy(createdBy);
////
////        LeaveTransaction savedUsage =
////                leaveTransactionRepository.save(usageTransaction);
////
////        // Record which accrual transactions supplied the used days.
////        List<LeaveTransactionAllocation> allocations =
////                new ArrayList<>();
////
////        for (AllocationPlan plan : allocationPlans) {
////
////            LeaveTransactionAllocation allocation =
////                    new LeaveTransactionAllocation();
////
////            allocation.setUsageTransaction(savedUsage);
////            allocation.setAccrualTransaction(
////                    plan.accrualTransaction()
////            );
////            allocation.setAllocatedDays(plan.days());
////
////            allocations.add(allocation);
////        }
////
////        allocationRepository.saveAll(allocations);
////    }
//
//    private record AllocationPlan(
//            LeaveTransaction accrualTransaction,
//            BigDecimal days
//    ) {
//    }
//}