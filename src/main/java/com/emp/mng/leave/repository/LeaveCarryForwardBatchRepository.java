package com.emp.mng.leave.repository;

import com.emp.mng.leave.entity.LeaveCarryForwardBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface LeaveCarryForwardBatchRepository
        extends JpaRepository<LeaveCarryForwardBatch, Long> {

    Optional<LeaveCarryForwardBatch> findByLeaveYearStartAndLeaveYearEnd(
            LocalDate leaveYearStart,
            LocalDate leaveYearEnd
    );
}

