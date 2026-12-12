package com.emp.mng.attendance.repository;

import com.emp.mng.attendance.entity.AttendanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRecordRepository
        extends JpaRepository<AttendanceRecord, Long> {

    Optional<AttendanceRecord> findByEmployee_IdAndAttendanceDate(
            Long employeeId,
            LocalDate attendanceDate
    );

    boolean existsByEmployee_IdAndAttendanceDate(
            Long employeeId,
            LocalDate attendanceDate
    );

    List<AttendanceRecord> findAllByEmployee_IdOrderByAttendanceDateDesc(
            Long employeeId
    );

    List<AttendanceRecord> findAllByEmployee_Department_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
            Long departmentId,
            LocalDate startDate,
            LocalDate endDate
    );

    List<AttendanceRecord> findAllByAttendanceDateBetweenOrderByAttendanceDateDesc(
            LocalDate startDate,
            LocalDate endDate
    );
}