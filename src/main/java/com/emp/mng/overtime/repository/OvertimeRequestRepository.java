package com.emp.mng.overtime.repository;

import com.emp.mng.overtime.entity.OvertimeRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OvertimeRequestRepository extends JpaRepository<OvertimeRequest, Long> {
    List<OvertimeRequest> findAllByEmployee_IdOrderByWorkDateDescIdDesc(Long employeeId);
    List<OvertimeRequest> findAllByStatusOrderByWorkDateDescIdDesc(String status);
}
