package com.emp.mng.leave.repository;

import com.emp.mng.leave.entity.LeaveCarryForwardItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LeaveCarryForwardItemRepository
        extends JpaRepository<LeaveCarryForwardItem, Long> {

    List<LeaveCarryForwardItem> findAllByBatch_IdOrderByEmployee_IdAscIdAsc(
            Long batchId
    );

    boolean existsByBatch_IdAndSourceTransaction_Id(
            Long batchId,
            Long sourceTransactionId
    );
}