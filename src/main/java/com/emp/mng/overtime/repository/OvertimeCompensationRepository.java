package com.emp.mng.overtime.repository;

import com.emp.mng.overtime.entity.OvertimeCompensation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OvertimeCompensationRepository extends JpaRepository<OvertimeCompensation,Long> {
    List<OvertimeCompensation> findAllByOvertimeRequest_Id(Long overtimeRequestId);
    boolean existsByOvertimeApproval_Id(Long approvalId);
}
