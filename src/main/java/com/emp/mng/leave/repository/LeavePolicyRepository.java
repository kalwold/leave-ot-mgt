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

    @Query("""
    SELECT CASE WHEN COUNT(p) > 0 THEN true ELSE false END
    FROM LeavePolicy p
    WHERE p.leaveType.id = :leaveTypeId
      AND (:excludeId IS NULL OR p.id <> :excludeId)
      AND (:effectiveTo IS NULL OR p.effectiveFrom <= :effectiveTo)
      AND (p.effectiveTo IS NULL OR p.effectiveTo >= :effectiveFrom)
""")
    boolean existsOverlappingPolicy(
            @Param("leaveTypeId") Long leaveTypeId,
            @Param("effectiveFrom") LocalDate effectiveFrom,
            @Param("effectiveTo") LocalDate effectiveTo,
            @Param("excludeId") Long excludeId
    );
}
