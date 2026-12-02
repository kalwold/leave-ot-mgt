package com.emp.mng.leave.service;

import com.emp.mng.leave.dto.LeaveCarryForwardBatchResponse;
import com.emp.mng.leave.entity.*;
import com.emp.mng.leave.repository.*;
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
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LeaveCarryForwardService {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Africa/Addis_Ababa");

    private final LeaveCarryForwardBatchRepository batchRepository;
    private final LeaveCarryForwardItemRepository itemRepository;
    private final LeaveTransactionRepository transactionRepository;
    private final LeaveTransactionAllocationRepository allocationRepository;
    private final LeavePolicyRepository policyRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

    @Transactional
    public Long createDraft(
            LocalDate leaveYearStart,
            LocalDate leaveYearEnd
    ) {

        User currentUser = getAuthenticatedAdmin();

        if (leaveYearStart == null || leaveYearEnd == null
                || leaveYearEnd.isBefore(leaveYearStart)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid leave year dates"
            );
        }

        if (leaveYearEnd.isAfter(LocalDate.now(BUSINESS_ZONE))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The leave year must have ended before carry-forward processing"
            );
        }

        if (batchRepository.findByLeaveYearStartAndLeaveYearEnd(
                leaveYearStart, leaveYearEnd).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A carry-forward batch already exists for this leave year"
            );
        }

        List<LeaveTransaction> sources =
                transactionRepository.findEligibleSourcesForCarryForward(
                        List.of("ACCRUAL", "CARRY_FORWARD_IN"),
                        leaveYearEnd
                );

        // Group valid allocations by employee and leave type.
        Map<EmployeeLeaveKey, List<LeaveTransaction>> groupedSources =
                sources.stream()
                        .collect(Collectors.groupingBy(
                                transaction -> new EmployeeLeaveKey(
                                        transaction.getEmployee().getId(),
                                        transaction.getLeaveType().getId()
                                )
                        ));

        LeaveCarryForwardBatch batch = new LeaveCarryForwardBatch();

        batch.setLeaveYearStart(leaveYearStart);
        batch.setLeaveYearEnd(leaveYearEnd);
        batch.setStatus("DRAFT");
        batch.setCreatedBy(currentUser);

        LeaveCarryForwardBatch savedBatch =
                batchRepository.save(batch);

        List<LeaveCarryForwardItem> items = new ArrayList<>();

        for (List<LeaveTransaction> employeeSources
                : groupedSources.values()) {

            if (employeeSources.isEmpty()) {
                continue;
            }

            LeaveTransaction firstSource = employeeSources.get(0);

            LeavePolicy policy =
                    policyRepository.findApplicablePolicy(
                            firstSource.getLeaveType().getId(),
                            leaveYearEnd,
                            leaveYearEnd
                    ).orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "No applicable leave policy found for leave type "
                                    + firstSource.getLeaveType().getCode()
                    ));

            BigDecimal carryForwardLimit = policy.getCarryForwardDays();

            if (carryForwardLimit == null
                    || carryForwardLimit.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            // Carry forward earliest-expiring leave first.
            employeeSources.sort(
                    Comparator.comparing(
                            LeaveTransaction::getExpiresOn,
                            Comparator.nullsLast(Comparator.naturalOrder())
                    ).thenComparing(
                            LeaveTransaction::getTransactionDate
                    ).thenComparing(
                            LeaveTransaction::getId
                    )
            );

            BigDecimal remainingCarryForward = carryForwardLimit;

            for (LeaveTransaction source : employeeSources) {

                BigDecimal allocated =
                        allocationRepository
                                .sumAllocatedDaysByAccrualTransactionIdAsOfDate(
                                        source.getId(),
                                        leaveYearEnd
                                );
//
//                BigDecimal carriedOut =
//                        transactionRepository.sumBySourceTransactionAndType(
//                                source.getId(),
//                                "CARRY_FORWARD_OUT"
//                        );
//
//                BigDecimal previouslyExpired =
//                        transactionRepository.sumBySourceTransactionAndType(
//                                source.getId(),
//                                "EXPIRY"
//                        );
                BigDecimal carriedOut =
                        transactionRepository.sumBySourceTransactionAndType(
                                source.getId(),
                                "CARRY_FORWARD_OUT",
                                leaveYearEnd
                        );

                BigDecimal previouslyExpired =
                        transactionRepository.sumBySourceTransactionAndType(
                                source.getId(),
                                "EXPIRY",
                                leaveYearEnd
                        );

                if (allocated == null) allocated = BigDecimal.ZERO;
                if (carriedOut == null) carriedOut = BigDecimal.ZERO;
                if (previouslyExpired == null) {
                    previouslyExpired = BigDecimal.ZERO;
                }

                BigDecimal eligibleDays = source.getQuantity()
                        .subtract(allocated)
                        .subtract(carriedOut)
                        .subtract(previouslyExpired);

                if (eligibleDays.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }

                BigDecimal carryDays =
                        eligibleDays.min(remainingCarryForward);

                BigDecimal expiredDays =
                        eligibleDays.subtract(carryDays);

                LocalDate newExpiryDate = null;

                if (carryDays.compareTo(BigDecimal.ZERO) > 0
                        && policy.getCarryForwardExpiryMonths() != null
                        && policy.getCarryForwardExpiryMonths() > 0) {

                    newExpiryDate = leaveYearEnd.plusMonths(
                            policy.getCarryForwardExpiryMonths()
                    );
                }

                LeaveCarryForwardItem item =
                        new LeaveCarryForwardItem();

                item.setBatch(savedBatch);
                item.setEmployee(source.getEmployee());
                item.setSourceTransaction(source);
                item.setEligibleDays(eligibleDays);
                item.setCarryForwardDays(carryDays);
                item.setExpiredDays(expiredDays);
                item.setNewExpiryDate(newExpiryDate);

                items.add(item);

                remainingCarryForward =
                        remainingCarryForward.subtract(carryDays);
            }
        }

        itemRepository.saveAll(items);

        return savedBatch.getId();
    }

    @Transactional
    public int confirmDraft(Long batchId) {

        User currentUser = getAuthenticatedAdmin();

        LeaveCarryForwardBatch batch =
                batchRepository.findById(batchId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Carry-forward batch not found"
                        ));

        if (!"DRAFT".equals(batch.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only DRAFT batches can be confirmed"
            );
        }

        List<LeaveCarryForwardItem> items =
                itemRepository.findAllByBatch_IdOrderByEmployee_IdAscIdAsc(
                        batchId
                );

        int transactionCount = 0;

        for (LeaveCarryForwardItem item : items) {

            LeaveTransaction source = item.getSourceTransaction();

            BigDecimal carryDays = item.getCarryForwardDays();
            BigDecimal expiredDays = item.getExpiredDays();

            // Transfer eligible days out of the original allocation.
            if (carryDays.compareTo(BigDecimal.ZERO) > 0) {

                LeaveTransaction carryOut = new LeaveTransaction();

                carryOut.setEmployee(item.getEmployee());
                carryOut.setLeaveType(source.getLeaveType());
                carryOut.setPolicy(source.getPolicy());
                carryOut.setTransactionType("CARRY_FORWARD_OUT");
                carryOut.setQuantity(carryDays);
                carryOut.setTransactionDate(batch.getLeaveYearEnd());
                carryOut.setSourceTransaction(source);
                carryOut.setCreatedBy(currentUser);
                carryOut.setDescription(
                        "Carry-forward out from transaction #"
                                + source.getId()
                );

                transactionRepository.save(carryOut);

                // Create the new entitlement in the next leave year.
                LeaveTransaction carryIn = new LeaveTransaction();

                carryIn.setEmployee(item.getEmployee());
                carryIn.setLeaveType(source.getLeaveType());
                carryIn.setPolicy(source.getPolicy());
                carryIn.setTransactionType("CARRY_FORWARD_IN");
                carryIn.setQuantity(carryDays);
                carryIn.setTransactionDate(
                        batch.getLeaveYearEnd().plusDays(1)
                );
                carryIn.setExpiresOn(item.getNewExpiryDate());
                carryIn.setSourceTransaction(source);
                carryIn.setCreatedBy(currentUser);
                carryIn.setDescription(
                        "Carry-forward in from transaction #"
                                + source.getId()
                );

                transactionRepository.save(carryIn);

                transactionCount += 2;
            }

            // Expire unused days that cannot be carried forward.
            if (expiredDays.compareTo(BigDecimal.ZERO) > 0) {

                LeaveTransaction expiry = new LeaveTransaction();

                expiry.setEmployee(item.getEmployee());
                expiry.setLeaveType(source.getLeaveType());
                expiry.setPolicy(source.getPolicy());
                expiry.setTransactionType("EXPIRY");
                expiry.setQuantity(expiredDays);
                expiry.setTransactionDate(
                        batch.getLeaveYearEnd().plusDays(1)
                );
                expiry.setSourceTransaction(source);
                expiry.setCreatedBy(currentUser);
                expiry.setDescription(
                        "Year-end expiry from transaction #"
                                + source.getId()
                );

                transactionRepository.save(expiry);

                transactionCount++;
            }
        }

        batch.setStatus("CONFIRMED");
        batch.setConfirmedBy(currentUser);
        batch.setConfirmedAt(OffsetDateTime.now());

        batchRepository.save(batch);

        return transactionCount;
    }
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
                    "Only administrators can process carry-forward"
            );
        }

        return currentUser;
    }

    private record EmployeeLeaveKey(
            Long employeeId,
            Long leaveTypeId
    ) {}

    @Transactional(readOnly = true)
    public LeaveCarryForwardBatchResponse getBatch(Long batchId) {

        getAuthenticatedAdmin();

        LeaveCarryForwardBatch batch =
                batchRepository.findById(batchId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Carry-forward batch not found"
                        ));

        List<LeaveCarryForwardItem> items =
                itemRepository.findAllByBatch_IdOrderByEmployee_IdAscIdAsc(
                        batchId
                );

        List<LeaveCarryForwardBatchResponse.Item> itemResponses =
                items.stream()
                        .map(item -> new LeaveCarryForwardBatchResponse.Item(
                                item.getId(),
                                item.getEmployee().getId(),
                                item.getEmployee().getEmployeeNo(),
                                item.getEmployee().getFullName(),
                                item.getSourceTransaction().getId(),
                                item.getEligibleDays(),
                                item.getCarryForwardDays(),
                                item.getExpiredDays(),
                                item.getNewExpiryDate()
                        ))
                        .toList();

        return new LeaveCarryForwardBatchResponse(
                batch.getId(),
                batch.getLeaveYearStart(),
                batch.getLeaveYearEnd(),
                batch.getStatus(),
                batch.getCreatedBy() != null
                        ? batch.getCreatedBy().getUsername() : null,
                batch.getConfirmedBy() != null
                        ? batch.getConfirmedBy().getUsername() : null,
                batch.getCreatedAt(),
                batch.getConfirmedAt(),
                itemResponses
        );
    }
}