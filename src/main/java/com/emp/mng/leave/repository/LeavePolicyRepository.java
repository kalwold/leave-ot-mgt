package com.emp.mng.leave.repository;

import com.emp.mng.leave.entity.LeavePolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface LeavePolicyRepository extends JpaRepository<LeavePolicy, Long> {
    List<LeavePolicy> findAllByLeaveType_Id(Long leaveTypeId);

    List<LeavePolicy> findAllByActiveTrue();

    Optional<LeavePolicy> findByLeaveType_IdAndActiveTrue(Long leaveTypeId);

    boolean existsByLeaveType_IdAndEffectiveFrom(
            Long leaveTypeId,
            java.time.LocalDate effectiveFrom
    );

//    @Query("""
//    SELECT CASE WHEN COUNT(p) > 0 THEN true ELSE false END
//    FROM LeavePolicy p
//
//       WHERE p.leaveType.id = :leaveTypeId
//            AND p.id <> COALESCE(:excludeId, -1)
//            AND p.effectiveFrom <= COALESCE(:effectiveTo, :effectiveFrom)
//            AND (p.effectiveTo IS NULL OR p.effectiveTo >= :effectiveFrom)
//""")
//    boolean existsOverlappingPolicy(
//            @Param("leaveTypeId") Long leaveTypeId,
//            @Param("effectiveFrom") LocalDate effectiveFrom,
//            @Param("effectiveTo") LocalDate effectiveTo,
//            @Param("excludeId") Long excludeId
//    );

    @Query("""
    SELECT CASE WHEN COUNT(p) > 0 THEN true ELSE false END
    FROM LeavePolicy p
    WHERE p.leaveType.id = :leaveTypeId
      AND p.id <> :excludeId
      AND p.effectiveFrom <= :effectiveTo
      AND (p.effectiveTo IS NULL OR p.effectiveTo >= :effectiveFrom)
""")
    boolean existsOverlappingPolicyWithEndDate(
            @Param("leaveTypeId") Long leaveTypeId,
            @Param("effectiveFrom") LocalDate effectiveFrom,
            @Param("effectiveTo") LocalDate effectiveTo,
            @Param("excludeId") Long excludeId
    );


    @Query("""
    SELECT CASE WHEN COUNT(p) > 0 THEN true ELSE false END
    FROM LeavePolicy p
    WHERE p.leaveType.id = :leaveTypeId
      AND p.id <> :excludeId
      AND (p.effectiveTo IS NULL OR p.effectiveTo >= :effectiveFrom)
""")
    boolean existsOverlappingPolicyWithoutEndDate(
            @Param("leaveTypeId") Long leaveTypeId,
            @Param("effectiveFrom") LocalDate effectiveFrom,
            @Param("excludeId") Long excludeId
    );

    @Query("""
    SELECT p
    FROM LeavePolicy p
    WHERE p.leaveType.id = :leaveTypeId
      AND p.active = true
      AND p.effectiveFrom <= :startDate
      AND (p.effectiveTo IS NULL OR p.effectiveTo >= :endDate)
""")
    Optional<LeavePolicy> findApplicablePolicy(
            @Param("leaveTypeId") Long leaveTypeId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
    SELECT p
    FROM LeavePolicy p
    WHERE p.active = true
      AND p.accrualEnabled = true
      AND p.accrualFrequency = 'MONTHLY'
      AND p.effectiveFrom <= :accrualDate
      AND (p.effectiveTo IS NULL OR p.effectiveTo >= :accrualDate)
""")
    List<LeavePolicy> findMonthlyAccrualPolicies(
            @Param("accrualDate") LocalDate accrualDate
    );


    @Query("""
    SELECT p
    FROM LeavePolicy p
    WHERE p.active = true
      AND p.accrualEnabled = true
      AND p.accrualFrequency = 'MONTHLY'
      AND p.effectiveFrom <= :endDate
      AND (p.effectiveTo IS NULL OR p.effectiveTo >= :startDate)
""")
    List<LeavePolicy> findMonthlyAccrualPoliciesForPeriod(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
}
