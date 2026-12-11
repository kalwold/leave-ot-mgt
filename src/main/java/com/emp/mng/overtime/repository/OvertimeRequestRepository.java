package com.emp.mng.overtime.repository;

import com.emp.mng.overtime.entity.OvertimeRequest;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OvertimeRequestRepository extends JpaRepository<OvertimeRequest, Long> {
    List<OvertimeRequest> findAllByEmployee_IdOrderByWorkDateDescIdDesc(Long employeeId);
    List<OvertimeRequest> findAllByStatusOrderByWorkDateDescIdDesc(String status);
    boolean existsByEmployee_IdAndStatusInAndExpectedStartAtLessThanAndExpectedEndAtGreaterThan(
            Long employeeId,
            Collection<String> statuses,
            OffsetDateTime requestedEndAt,
            OffsetDateTime requestedStartAt
    );
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT o
        FROM OvertimeRequest o
        WHERE o.id = :requestId
        """)
    Optional<OvertimeRequest> findByIdForUpdate(
            @Param("requestId") Long requestId
    );
}
