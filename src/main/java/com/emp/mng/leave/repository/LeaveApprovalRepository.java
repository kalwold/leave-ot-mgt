package com.emp.mng.leave.repository;

import com.emp.mng.leave.entity.LeaveApproval;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LeaveApprovalRepository
        extends JpaRepository<LeaveApproval, Long> {

    List<LeaveApproval> findAllByLeaveRequest_IdOrderByApprovalStepAscDecidedAtAsc(
            Long leaveRequestId
    );
}