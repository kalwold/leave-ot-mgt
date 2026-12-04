package com.emp.mng.employee.repository;

import com.emp.mng.employee.entity.EmployeeSalaryHistory;
import org.springframework.data.jpa.repository.JpaRepository;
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
          AND (s.effectiveTo IS NULL OR s.effectiveTo >= :workDate)
        ORDER BY s.effectiveFrom DESC
    """)
    List<EmployeeSalaryHistory> findApplicableSalaryHistory(
            @Param("employeeId") Long employeeId,
            @Param("workDate") LocalDate workDate
    );
}