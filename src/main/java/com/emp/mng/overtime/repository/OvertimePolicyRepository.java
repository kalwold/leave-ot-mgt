package com.emp.mng.overtime.repository;

import com.emp.mng.overtime.entity.OvertimePolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface OvertimePolicyRepository extends JpaRepository<OvertimePolicy, Long> {

    @Query("""
    SELECT CASE WHEN COUNT(p) > 0 THEN true ELSE false END
    FROM OvertimePolicy p
    WHERE p.overtimeCategory.id = :overtimeCategoryId
    AND p.effectiveFrom <= :effectiveTo
      AND (p.effectiveTo IS NULL OR p.effectiveTo >= :effectiveFrom)
""")
    boolean existsOverlappingPolicyWithEndDate(
            @Param("effectiveFrom") LocalDate effectiveFrom,
            @Param("effectiveTo") LocalDate effectiveTo,
            @Param("overtimeCategoryId") Long overtimeCategoryId
    );


    @Query("""
    SELECT CASE WHEN COUNT(p) > 0 THEN true ELSE false END
    FROM OvertimePolicy p
    WHERE p.overtimeCategory.id = :overtimeCategoryId
    AND (p.effectiveTo IS NULL OR p.effectiveTo >= :effectiveFrom)
""")
    boolean existsOverlappingPolicyWithoutEndDate(
            @Param("effectiveFrom") LocalDate effectiveFrom,
            @Param("overtimeCategoryId") Long overtimeCategoryId

    );


    @Query("""
 SELECT p
        FROM OvertimePolicy p
        WHERE p.overtimeCategory.id = :categoryId
        AND p.active = true
        AND p.effectiveFrom <= :workDate
        AND (p.effectiveTo IS NULL OR p.effectiveTo >= :workDate)
        ORDER BY p.priority ASC
        
        
""")
    List<OvertimePolicy> findApplicablePolicies(
            @Param("categoryId") Long categoryId,
            @Param("workDate") LocalDate workDate
            );


    @Query("""
        SELECT p FROM OvertimePolicy p
        JOIN FETCH p.overtimeCategory
        ORDER BY p.overtimeCategory.id ASC, p.effectiveFrom DESC
        """)
    List<OvertimePolicy> findAllPolicies();
}

