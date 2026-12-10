package com.emp.mng.employee.repository;

import com.emp.mng.employee.entity.EmployeeSalaryHistory;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface EmployeeSalaryHistoryRepository
        extends JpaRepository<EmployeeSalaryHistory, Long> {

    @Query("""
        SELECT s
        FROM EmployeeSalaryHistory s
        WHERE s.employee.id = :employeeId
          AND s.effectiveFrom <= :workDate
          AND (s.effectiveTo IS NULL OR s.effectiveTo > :workDate)
        ORDER BY s.effectiveFrom DESC
    """)
    List<EmployeeSalaryHistory> findApplicableSalaryHistory(
            @Param("employeeId") Long employeeId,
            @Param("workDate") LocalDate workDate
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    SELECT s
    FROM EmployeeSalaryHistory s
    WHERE s.employee.id = :employeeId
      AND s.effectiveTo IS NULL
    ORDER BY s.effectiveFrom DESC
""")
    List<EmployeeSalaryHistory> findOpenSalaryHistoryForUpdate(
            @Param("employeeId") Long employeeId
    );

    List<EmployeeSalaryHistory> findAllByEmployee_IdOrderByEffectiveFromDesc(
            Long employeeId
    );
}