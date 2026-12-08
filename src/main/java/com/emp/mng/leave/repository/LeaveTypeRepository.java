package com.emp.mng.leave.repository;

import com.emp.mng.leave.entity.LeaveType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeaveTypeRepository extends JpaRepository<LeaveType, Long> {

    Optional<LeaveType> findByCode(String code);
    Boolean existsByCode(String code);
    List<LeaveType> findAllByActiveTrue();
    Optional<LeaveType> findByCodeAndActiveTrue(String code);
}
