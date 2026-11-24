package com.emp.mng.leave.repository;

import com.emp.mng.leave.entity.LeavePolicy;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
