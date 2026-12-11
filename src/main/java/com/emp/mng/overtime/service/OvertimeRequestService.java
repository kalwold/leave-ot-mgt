package com.emp.mng.overtime.service;

import com.emp.mng.employee.entity.Employee;
import com.emp.mng.overtime.dto.OvertimeRequestCreateRequest;
import com.emp.mng.overtime.dto.OvertimeRequestResponse;
import com.emp.mng.overtime.entity.OvertimeCategory;
import com.emp.mng.overtime.entity.OvertimeRequest;
import com.emp.mng.overtime.repository.OvertimeCategoryRepository;
import com.emp.mng.overtime.repository.OvertimeRequestRepository;
import com.emp.mng.schedule.entity.Holiday;
import com.emp.mng.schedule.repository.HolidayRepository;
import com.emp.mng.user.entity.User;
import com.emp.mng.user.repository.UserRepository;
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
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional
public class OvertimeRequestService {

    private static final ZoneId BUSINESS_ZONE =
            ZoneId.of("Africa/Addis_Ababa");

    private final OvertimeRequestRepository overtimeRequestRepository;
    private final OvertimeCategoryRepository overtimeCategoryRepository;
    private final UserRepository userRepository;
    private final HolidayRepository holidayRepository;

    public OvertimeRequestResponse createRequest(
            OvertimeRequestCreateRequest request) {

        User currentUser = getAuthenticatedUser();

        Employee employee = currentUser.getEmployee();

        if (employee == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is not associated with an employee"
            );
        }

        if (!"ACTIVE".equalsIgnoreCase(employee.getEmploymentStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only active employees can submit overtime requests"
            );
        }

        if (request.getOvertimeType() == null
                || request.getOvertimeType().isBlank()
                || request.getWorkDate() == null
                || request.getExpectedStartAt() == null
                || request.getExpectedEndAt() == null
                || request.getReason() == null
                || request.getReason().isBlank()
                || request.getOvertimeCategoryCode() == null
                || request.getOvertimeCategoryCode().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "All overtime request fields are required"
            );
        }

        if (!request.getExpectedEndAt()
                .isAfter(request.getExpectedStartAt())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expected end time must be after expected start time"
            );
        }


//        if (request.getWorkDate().isAfter(LocalDate.now(BUSINESS_ZONE))) {
//            throw new ResponseStatusException(
//                    HttpStatus.BAD_REQUEST,
//                    "Overtime work date cannot be in the future"
//            );
//        }
        LocalDate expectedWorkDate =
                request.getExpectedStartAt()
                        .atZoneSameInstant(BUSINESS_ZONE)
                        .toLocalDate();

        if (!expectedWorkDate.equals(request.getWorkDate())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Work date must match the expected overtime start date"
            );
        }
//
//        OvertimeCategory category =
//                overtimeCategoryRepository
//                        .findByCodeAndActiveTrue(
//                                request.getOvertimeType()
//                                        .trim().toUpperCase()
//                        )
//                        .orElseThrow(() -> new ResponseStatusException(
//                                HttpStatus.BAD_REQUEST,
//                                "Invalid or inactive overtime category"
//                        ));

        String overtimeType = request.getOvertimeType()
                .trim()
                .toUpperCase(Locale.ROOT);

        if (!List.of("PLANNED", "UNPLANNED").contains(overtimeType)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Overtime type must be PLANNED or UNPLANNED"
            );
        }

        List<String> blockingStatuses = List.of(
                "SUBMITTED",
                "APPROVED"
        );
        boolean hasOverlap =
                overtimeRequestRepository
                        .existsByEmployee_IdAndStatusInAndExpectedStartAtLessThanAndExpectedEndAtGreaterThan(
                                employee.getId(),
                                blockingStatuses,
                                request.getExpectedEndAt(),
                                request.getExpectedStartAt()
                        );
        if (hasOverlap) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "You already have an overtime request that overlaps with this time period"
            );
        }
        OvertimeCategory category =
                overtimeCategoryRepository.findByCodeAndActiveTrue(
                        request.getOvertimeCategoryCode()
                                .trim().toUpperCase(Locale.ROOT)
                ).orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Invalid or inactive overtime category"
                ));

        List<Holiday> applicableHolidays =
                holidayRepository.findApplicableHolidays(
                        employee.getDepartment().getId(),
                        request.getWorkDate(),
                        request.getWorkDate()
                );

        Holiday applicableHoliday = applicableHolidays.stream()
                .filter(h -> h.getDepartment() != null)
                .findFirst()
                .orElseGet(() -> applicableHolidays.stream()
                        .filter(h -> h.getDepartment() == null)
                        .findFirst()
                        .orElse(null));

        boolean isPublicHoliday = applicableHoliday != null
                && !Boolean.TRUE.equals(
                applicableHoliday.getWorkingDayOverride()
        );

        boolean isPublicHolidayCategory =
                "PUBLIC_HOLIDAY".equalsIgnoreCase(category.getCode());

        if (isPublicHoliday && !isPublicHolidayCategory) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Overtime on a public holiday must use the PUBLIC_HOLIDAY category"
            );
        }

        if (!isPublicHoliday && isPublicHolidayCategory) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "PUBLIC_HOLIDAY category can only be used on an applicable public holiday"
            );
        }
        BigDecimal requestedHours = BigDecimal.valueOf(
                Duration.between(
                        request.getExpectedStartAt(),
                        request.getExpectedEndAt()
                ).toMinutes()
        ).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);

        OvertimeRequest overtimeRequest = new OvertimeRequest();

        overtimeRequest.setEmployee(employee);
        overtimeRequest.setOvertimeType(overtimeType);
        overtimeRequest.setOvertimeCategory(category);
        overtimeRequest.setWorkDate(request.getWorkDate());
        overtimeRequest.setExpectedStartAt(request.getExpectedStartAt());
        overtimeRequest.setExpectedEndAt(request.getExpectedEndAt());
        overtimeRequest.setRequestedHours(requestedHours);
        overtimeRequest.setReason(request.getReason().trim());
        overtimeRequest.setStatus("SUBMITTED");
        overtimeRequest.setSubmittedAt(OffsetDateTime.now(BUSINESS_ZONE));

        OvertimeRequest savedRequest =
                overtimeRequestRepository.save(overtimeRequest);

        return toResponse(savedRequest);
    }

    private User getAuthenticatedUser() {

        String username =
                SecurityContextHolder.getContext()
                        .getAuthentication()
                        .getName();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User account not found"
                ));

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User account is not active"
            );
        }

        return user;
    }

    public List<OvertimeRequestResponse> getAllOvertimeRequests(){
        return overtimeRequestRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }
    public List<OvertimeRequestResponse> getAllEmployeesOvertimeRequests(Long empId){
        return overtimeRequestRepository.findAllByEmployee_IdOrderByWorkDateDescIdDesc(empId).stream()
                .map(this::toResponse)
                .toList();
    }

    private OvertimeRequestResponse toResponse(
            OvertimeRequest request) {

        OvertimeRequestResponse response =
                new OvertimeRequestResponse();

        response.setId(request.getId());
        response.setEmployeeId(request.getEmployee().getId());
        response.setEmployeeNo(request.getEmployee().getEmployeeNo());
        response.setEmployeeName(request.getEmployee().getFullName());
        response.setOvertimeType(request.getOvertimeType());
        response.setWorkDate(request.getWorkDate());
        response.setExpectedStartAt(request.getExpectedStartAt());
        response.setExpectedEndAt(request.getExpectedEndAt());
        response.setActualStartAt(request.getActualStartAt());
        response.setActualEndAt(request.getActualEndAt());
        response.setRequestedHours(request.getRequestedHours());
        response.setVerifiedHours(request.getVerifiedHours());
        response.setReason(request.getReason());
        response.setStatus(request.getStatus());
        response.setSubmittedAt(request.getSubmittedAt());
        response.setCompletedAt(request.getCompletedAt());
        response.setCreatedAt(request.getCreatedAt());

        return response;
    }
}