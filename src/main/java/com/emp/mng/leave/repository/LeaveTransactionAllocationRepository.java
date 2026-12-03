package com.emp.mng.leave.repository;

import com.emp.mng.leave.entity.LeaveTransactionAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface LeaveTransactionAllocationRepository extends JpaRepository<LeaveTransactionAllocation, Long> {

    // Find all deductions made from a particular accrual transaction.
    List<LeaveTransactionAllocation> findAllByAccrualTransaction_Id(
            Long accrualTransactionId
    );

    // Find all accrual deductions associated with a usage transaction.
    List<LeaveTransactionAllocation> findAllByUsageTransaction_Id(
            Long usageTransactionId
    );

    // Calculate how many days have already been consumed from an allocation.
//    @Query("""
//        SELECT COALESCE(SUM(a.allocatedDays), 0)
//        FROM LeaveTransactionAllocation a
//        WHERE a.accrualTransaction.id = :accrualTransactionId
//    """)
//    BigDecimal sumAllocatedDaysByAccrualTransactionId(
//            @Param("accrualTransactionId") Long accrualTransactionId
//    );
    @Query("""
    SELECT COALESCE(SUM(
        CASE
            WHEN a.usageTransaction.transactionType = 'REVERSAL'
                THEN -a.allocatedDays
            ELSE a.allocatedDays
        END
    ), 0)
    FROM LeaveTransactionAllocation a
    WHERE a.accrualTransaction.id = :accrualTransactionId
""")
    BigDecimal sumAllocatedDaysByAccrualTransactionId(
            @Param("accrualTransactionId") Long accrualTransactionId
    );

    @Query("""
    SELECT COALESCE(SUM(
        CASE
            WHEN a.usageTransaction.transactionType = 'REVERSAL'
                THEN -a.allocatedDays
            ELSE a.allocatedDays
        END
    ), 0)
    FROM LeaveTransactionAllocation a
    WHERE a.accrualTransaction.id = :accrualTransactionId
      AND a.usageTransaction.transactionDate <= :asOfDate
""")
    BigDecimal sumAllocatedDaysByAccrualTransactionIdAsOfDate(
            @Param("accrualTransactionId") Long accrualTransactionId,
            @Param("asOfDate") LocalDate asOfDate
    );
}
