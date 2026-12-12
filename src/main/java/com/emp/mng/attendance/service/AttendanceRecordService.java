package com.emp.mng.attendance.service;

import com.emp.mng.attendance.dto.AttendanceCreateRequest;
import com.emp.mng.attendance.dto.AttendanceResponse;
import com.emp.mng.attendance.dto.AttendanceUpdateRequest;
import com.emp.mng.attendance.entity.AttendanceRecord;
import com.emp.mng.attendance.repository.AttendanceRecordRepository;
import com.emp.mng.employee.entity.Employee;
import com.emp.mng.employee.repository.EmployeeRepository;
import com.emp.mng.schedule.service.LeaveDayCalculator;
import com.emp.mng.user.entity.User;
import com.emp.mng.user.repository.UserRepository;
import com.emp.mng.user.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AttendanceRecordService {
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final EmployeeRepository employeeRepository;
    private final UserRoleRepository userRoleRepository;
    private final UserRepository userRepository;
    private final LeaveDayCalculator leaveDayCalculator;

    public AttendanceResponse createAttendance(AttendanceCreateRequest request) {

        User currentUser = getAuthenticatedUser();
        List<String> roles = userRoleRepository.findAllByUser_Id(currentUser.getId())
                .stream()
                .map(userRole -> userRole.getRole().getRoleCode())
                .toList();

        if (!roles.contains("ADMIN") && !roles.contains("MANAGER")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only administrators and managers can record attendance"
            );
        }
        if (request.getEmployeeId() == null || request.getAttendanceDate() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Employee and attendance date are required"
            );
        }

        Employee employee = employeeRepository.findById(request.getEmployeeId())
                .orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Employee not found")
                );


        if (!"ACTIVE".equalsIgnoreCase(employee.getEmploymentStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Attendance can only be recorded for active employees"
            );
        }
        if (roles.contains("MANAGER") && !roles.contains("ADMIN")) {
            Employee managerEmployee = currentUser.getEmployee();

            if (managerEmployee == null ||
                    employee.getDepartment() == null ||
                    managerEmployee.getDepartment() == null ||
                    !managerEmployee.getDepartment().getId()
                            .equals(employee.getDepartment().getId())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only record attendance for employees in your department"
                );
            }
        }
        if (attendanceRecordRepository.existsByEmployee_IdAndAttendanceDate(
                employee.getId(), request.getAttendanceDate())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Attendance already exists for this employee and date"
            );
        }

        validateAttendanceTimes(
                request.getAttendanceDate(),
                request.getClockInAt(),
                request.getClockOutAt()
        );

        AttendanceRecord attendance = new AttendanceRecord();

        attendance.setEmployee(employee);
        attendance.setAttendanceDate(request.getAttendanceDate());
        attendance.setClockInAt(request.getClockInAt());
        attendance.setClockOutAt(request.getClockOutAt());
        attendance.setSource("MANUAL");
        attendance.setRemarks(request.getRemarks());
        attendance.setCreatedBy(currentUser);

        attendance.setTotalWorkingHours(
                leaveDayCalculator.calculateAttendanceWorkingHours(
                        employee.getDepartment().getId(),
                        request.getAttendanceDate(),
                        request.getClockInAt(),
                        request.getClockOutAt()
                )
        );

        AttendanceRecord saved = attendanceRecordRepository.save(attendance);

        return toResponse(saved);

    }
    public AttendanceResponse updateAttendance(Long attendanceId,
                                               AttendanceUpdateRequest request){

        User currentUser = getAuthenticatedUser();
        List<String> roles = userRoleRepository
                .findAllByUser_Id(currentUser.getId())
                .stream()
                .map(userRole -> userRole.getRole().getRoleCode())
                .toList();

        if (!roles.contains("ADMIN") && !roles.contains("MANAGER")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only administrators and managers can update attendance"
            );
        }

        AttendanceRecord attendance = attendanceRecordRepository.findById(attendanceId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Attendance record not found"
                ));

        Employee employee = attendance.getEmployee();
        if (roles.contains("MANAGER") && !roles.contains("ADMIN")) {
            Employee managerEmployee = currentUser.getEmployee();

            if (managerEmployee == null ||
                    managerEmployee.getDepartment() == null ||
                    employee.getDepartment() == null ||
                    !managerEmployee.getDepartment().getId()
                            .equals(employee.getDepartment().getId())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only update attendance in your department"
                );
            }
        }

        validateAttendanceTimes(
                attendance.getAttendanceDate(),
                request.getClockInAt(),
                request.getClockOutAt()
        );

        attendance.setClockInAt(request.getClockInAt());
        attendance.setClockOutAt(request.getClockOutAt());
        attendance.setRemarks(request.getRemarks());

        attendance.setTotalWorkingHours(
                leaveDayCalculator.calculateAttendanceWorkingHours(
                        attendance.getEmployee().getDepartment().getId(),
                        attendance.getAttendanceDate(),
                        request.getClockInAt(),
                        request.getClockOutAt()
                )
        );

        AttendanceRecord updated = attendanceRecordRepository.save(attendance);

        return toResponse(updated);
    }
    @Transactional(readOnly = true)
    public AttendanceResponse getAttendanceById(Long attendanceId) {

        User currentUser = getAuthenticatedUser();

        AttendanceRecord attendance = attendanceRecordRepository.findById(attendanceId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Attendance record not found"
                ));

        validateViewAccess(currentUser, attendance.getEmployee());

        return toResponse(attendance);
    }
    @Transactional(readOnly = true)
    public List<AttendanceResponse> getMyAttendance() {

        User currentUser = getAuthenticatedUser();

        if (currentUser.getEmployee() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No employee profile is associated with this account"
            );
        }

        return attendanceRecordRepository
                .findAllByEmployee_IdOrderByAttendanceDateDesc(
                        currentUser.getEmployee().getId()
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }
    @Transactional(readOnly = true)
    public List<AttendanceResponse> getDepartmentAttendance(
            LocalDate startDate,
            LocalDate endDate
    ) {
        User currentUser = getAuthenticatedUser();

        List<String> roles = userRoleRepository
                .findAllByUser_Id(currentUser.getId())
                .stream()
                .map(userRole -> userRole.getRole().getRoleCode())
                .toList();

        if (!roles.contains("ADMIN") && !roles.contains("MANAGER")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to view department attendance"
            );
        }

        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid attendance date range"
            );
        }

        if (roles.contains("ADMIN")) {
            return attendanceRecordRepository
                    .findAllByAttendanceDateBetweenOrderByAttendanceDateDesc(
                            startDate, endDate
                    )
                    .stream()
                    .map(this::toResponse)
                    .toList();
        }

        Employee managerEmployee = currentUser.getEmployee();

        if (managerEmployee == null || managerEmployee.getDepartment() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Manager is not assigned to a department"
            );
        }

        return attendanceRecordRepository
                .findAllByEmployee_Department_IdAndAttendanceDateBetweenOrderByAttendanceDateDesc(
                        managerEmployee.getDepartment().getId(),
                        startDate,
                        endDate
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }
    private void validateViewAccess(User currentUser, Employee employee) {

        List<String> roles = userRoleRepository
                .findAllByUser_Id(currentUser.getId())
                .stream()
                .map(userRole -> userRole.getRole().getRoleCode())
                .toList();

        if (roles.contains("ADMIN")) {
            return;
        }

        if (roles.contains("MANAGER")) {
            Employee managerEmployee = currentUser.getEmployee();

            if (managerEmployee != null &&
                    managerEmployee.getDepartment() != null &&
                    employee.getDepartment() != null &&
                    managerEmployee.getDepartment().getId()
                            .equals(employee.getDepartment().getId())) {
                return;
            }
        }

        if (roles.contains("EMPLOYEE") &&
                currentUser.getEmployee() != null &&
                currentUser.getEmployee().getId().equals(employee.getId())) {
            return;
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You are not authorized to view this attendance record"
        );
    }
    private User getAuthenticatedUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        return userRepository.findByUsername(username).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found")
        );
    }

    private void validateAttendanceTimes(LocalDate attendanceDate, OffsetDateTime clockInAt, OffsetDateTime clockOutAt) {
        ZoneId businessZone = ZoneId.of("Africa/Addis_Ababa");
        if (clockOutAt != null && clockInAt == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Clock-in time is required when clock-out time is provided"
            );
        }

        if (clockInAt != null &&
                !clockInAt.atZoneSameInstant(businessZone)
                        .toLocalDate().equals(attendanceDate)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Clock-in date must match attendance date"
            );
        }


        if (clockInAt != null && clockOutAt != null &&
                !clockOutAt.isAfter(clockInAt)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Clock-out time must be after clock-in time"
            );
        }
    }

    private BigDecimal calculateWorkingHours(OffsetDateTime clockInAt, OffsetDateTime clockOutAt) {
        if (clockInAt == null || clockOutAt == null) {
            return null;
        }

        long minutes = Duration.between(
                clockInAt,
                clockOutAt
        ).toMinutes();

        return BigDecimal.valueOf(minutes)
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);

    }

    private AttendanceResponse toResponse(AttendanceRecord attendanceRecord) {

        Employee employee = attendanceRecord.getEmployee();

        return AttendanceResponse.builder()
                .id(attendanceRecord.getId())
                .employeeId(employee.getId())
                .employeeNumber(employee.getEmployeeNo())
                .employeeName(employee.getFullName())
                .departmentId(employee.getDepartment() != null
                        ? employee.getDepartment().getId() : null)
                .departmentName(employee.getDepartment() != null
                        ? employee.getDepartment().getName() : null)
                .attendanceDate(attendanceRecord.getAttendanceDate())
                .clockInAt(attendanceRecord.getClockInAt())
                .clockOutAt(attendanceRecord.getClockOutAt())
                .totalWorkingHours(attendanceRecord.getTotalWorkingHours())
                .source(attendanceRecord.getSource())
                .remarks(attendanceRecord.getRemarks())
                .createdByUsername(attendanceRecord.getCreatedBy() != null
                        ? attendanceRecord.getCreatedBy().getUsername() : null)
                .createdAt(attendanceRecord.getCreatedAt())
                .updatedAt(attendanceRecord.getUpdatedAt())
                .build();


    }

}
