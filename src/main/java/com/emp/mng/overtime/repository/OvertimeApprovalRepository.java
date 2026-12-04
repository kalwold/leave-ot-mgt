package com.emp.mng.overtime.repository;

import com.emp.mng.overtime.entity.OvertimeApproval;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OvertimeApprovalRepository extends JpaRepository<OvertimeApproval, Long> {

    List<OvertimeApproval> findAllByOvertimeRequest_IdOrderByDecidedAtDesc(Long overtimeRequestId);
    List<OvertimeApproval> findFirstByOvertimeRequest_IdOrderByDecidedAtDesc(Long overtimeRequestId);
}
