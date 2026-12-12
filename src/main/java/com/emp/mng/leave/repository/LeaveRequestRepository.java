package com.emp.mng.leave.repository;

import com.emp.mng.leave.entity.LeaveRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {
    List<LeaveRequest> findAllByEmployee_Id(Long id);
    List<LeaveRequest> findAllByStatus(String status);
    List<LeaveRequest> findAllByEmployee_IdAndStatus(Long id , String status);
    boolean existsByEmployee_IdAndStatusInAndRequestedStartDateLessThanEqualAndRequestedEndDateGreaterThanEqual(
            Long employeeId,
            List<String> statuses,
            LocalDate requestedEndDate,
            LocalDate requestedStartDate
    );
    List<LeaveRequest> findAllByEmployee_IdOrSubmittedBy_Id(
            Long employeeId,
            Long submittedByUserId
    );
    List<LeaveRequest> findAllByEmployee_Department_Id(Long departmentId);

    List<LeaveRequest> findAllByEmployee_IdAndStatusAndRequestedStartDateLessThanEqualAndRequestedEndDateGreaterThanEqual(
            Long employeeId,
            String status,
            LocalDate attendanceDate,
            LocalDate attendanceDate2
    );
}
