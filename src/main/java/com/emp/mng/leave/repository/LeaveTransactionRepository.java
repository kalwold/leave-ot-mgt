package com.emp.mng.leave.repository;

import com.emp.mng.leave.entity.LeaveTransaction;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface LeaveTransactionRepository
        extends JpaRepository<LeaveTransaction, Long> {

    List<LeaveTransaction> findAllByEmployee_IdAndLeaveType_IdOrderByTransactionDateAscIdAsc(
            Long employeeId,
            Long leaveTypeId
    );

    List<LeaveTransaction> findAllByEmployee_IdOrderByTransactionDateDescIdDesc(
            Long employeeId
    );

    List<LeaveTransaction> findAllByOrderByTransactionDateDescIdDesc();

    List<LeaveTransaction> findAllByEmployee_Department_IdOrderByTransactionDateDescIdDesc(
            Long departmentId
    );

    boolean existsByLeaveRequest_IdAndTransactionType(
            Long leaveRequestId,
            String transactionType
    );

    List<LeaveTransaction> findAllByEmployee_IdAndLeaveType_IdAndTransactionDateLessThanEqualOrderByTransactionDateAscIdAsc(
            Long employeeId,
            Long leaveTypeId,
            LocalDate transactionDate
    );

    boolean existsByEmployee_IdAndLeaveType_IdAndPolicy_IdAndTransactionTypeAndTransactionDate(
            Long employeeId,
            Long leaveTypeId,
            Long policyId,
            String transactionType,
            LocalDate transactionDate
    );

    boolean existsByEmployee_IdAndLeaveType_IdAndPolicy_IdAndTransactionTypeAndTransactionDateAndDescription(
            Long employeeId,
            Long leaveTypeId,
            Long policyId,
            String transactionType,
            LocalDate transactionDate,
            String description
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    SELECT t
    FROM LeaveTransaction t
    WHERE t.employee.id = :employeeId
      AND t.leaveType.id = :leaveTypeId
      AND t.transactionType IN ('ACCRUAL', 'CARRY_FORWARD_IN')
      AND t.transactionDate <= :cutoffDate
      AND (t.expiresOn IS NULL OR t.expiresOn >= :approvedStartDate)
    ORDER BY
      CASE WHEN t.expiresOn IS NULL THEN 1 ELSE 0 END,
      t.expiresOn ASC,
      t.transactionDate ASC,
      t.id ASC
""")
    List<LeaveTransaction> findEligibleAccrualsForUpdate(
            @Param("employeeId") Long employeeId,
            @Param("leaveTypeId") Long leaveTypeId,
            @Param("cutoffDate") LocalDate cutoffDate,
            @Param("approvedStartDate") LocalDate approvedStartDate
    );

    Optional<LeaveTransaction> findByLeaveRequest_IdAndTransactionType(
            Long leaveRequestId,
            String transactionType
    );

    boolean existsBySourceTransaction_IdAndTransactionType(
            Long sourceTransactionId,
            String transactionType
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    SELECT t
    FROM LeaveTransaction t
    WHERE t.transactionType IN ('ACCRUAL', 'CARRY_FORWARD_IN')
      AND t.expiresOn IS NOT NULL
      AND t.expiresOn < :asOfDate
      AND t.transactionDate <= :asOfDate
    ORDER BY t.expiresOn ASC, t.id ASC
""")
    List<LeaveTransaction> findExpiredAccrualsForUpdate(
            @Param("asOfDate") LocalDate asOfDate
    );
    List<LeaveTransaction>
    findAllByTransactionTypeAndTransactionDateBetweenOrderByEmployee_IdAscTransactionDateAscIdAsc(
            String transactionType,
            LocalDate startDate,
            LocalDate endDate
    );
    //    @Query("""
//    SELECT COALESCE(SUM(t.quantity), 0)
//    FROM LeaveTransaction t
//    WHERE t.sourceTransaction.id = :sourceTransactionId
//      AND t.transactionType = :transactionType
//""")
//    BigDecimal sumBySourceTransactionAndType(
//            @Param("sourceTransactionId") Long sourceTransactionId,
//            @Param("transactionType") String transactionType
//    );
    @Query("""
    SELECT COALESCE(SUM(t.quantity), 0)
    FROM LeaveTransaction t
    WHERE t.sourceTransaction.id = :sourceTransactionId
      AND t.transactionType = :transactionType
      AND t.transactionDate <= :asOfDate
""")
    BigDecimal sumBySourceTransactionAndType(
            @Param("sourceTransactionId") Long sourceTransactionId,
            @Param("transactionType") String transactionType,
            @Param("asOfDate") LocalDate asOfDate
    );

    @Query("""
    SELECT t
    FROM LeaveTransaction t
    WHERE t.transactionType IN :transactionTypes
      AND t.transactionDate <= :asOfDate
      AND (t.expiresOn IS NULL OR t.expiresOn >= :asOfDate)
    ORDER BY t.employee.id, t.leaveType.id,
             t.transactionDate, t.id
""")
    List<LeaveTransaction> findEligibleSourcesForCarryForward(
            @Param("transactionTypes") List<String> transactionTypes,
            @Param("asOfDate") LocalDate asOfDate
    );
}