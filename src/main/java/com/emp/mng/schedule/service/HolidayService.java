package com.emp.mng.schedule.service;

import com.emp.mng.department.entity.Department;
import com.emp.mng.department.repository.DepartmentRepository;
import com.emp.mng.schedule.dto.HolidayCreateRequest;
import com.emp.mng.schedule.dto.HolidayResponse;
import com.emp.mng.schedule.entity.Holiday;
import com.emp.mng.schedule.repository.HolidayRepository;
import com.emp.mng.user.entity.User;
import com.emp.mng.user.repository.UserRepository;
import com.emp.mng.user.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HolidayService {
    private final HolidayRepository holidayRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;

    @Transactional
    public HolidayResponse createHoliday(HolidayCreateRequest request) {

        User currentUser = getAuthenticatedUser();
        validateAdminAccess(currentUser);

        if (request.getHolidayDate() == null
                || request.getName() == null
                || request.getName().isBlank()
                || request.getWorkingDayOverride() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Holiday date, name and working day override are required"
            );
        }
        if (request.getDepartmentId() == null) {

            if (holidayRepository.existsByHolidayDateAndDepartmentIsNull(
                    request.getHolidayDate())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "An organization-wide holiday already exists for this date"
                );
            }

        } else {

            if (holidayRepository.existsByHolidayDateAndDepartment_Id(
                    request.getHolidayDate(),
                    request.getDepartmentId())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "A holiday already exists for this department and date"
                );
            }
        }
        if (request.getName().trim().length() > 150) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Holiday name cannot exceed 150 characters"
            );
        }

        Department department = null;

        if (request.getDepartmentId() != null) {
            department = departmentRepository.findById(request.getDepartmentId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Department not found"
                    ));

            if (!Boolean.TRUE.equals(department.getActive())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Cannot assign a holiday to an inactive department"
                );
            }
        }

        Holiday holiday = new Holiday();
        holiday.setDepartment(department);
        holiday.setHolidayDate(request.getHolidayDate());
        holiday.setName(request.getName().trim());
        holiday.setDescription(request.getDescription());
        holiday.setWorkingDayOverride(request.getWorkingDayOverride());
        holiday.setCreatedBy(currentUser.getId());

        return toResponse(holidayRepository.save(holiday));
    }

    @Transactional(readOnly = true)
    public List<HolidayResponse> getAllHolidays() {

        User currentUser = getAuthenticatedUser();

        return holidayRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public HolidayResponse updateHoliday(
            Long holidayId,
            HolidayCreateRequest request
    ) {
        User currentUser = getAuthenticatedUser();
        validateAdminAccess(currentUser);

        Holiday holiday = holidayRepository.findById(holidayId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Holiday not found"
                ));

        if (request.getHolidayDate() == null
                || request.getName() == null
                || request.getName().isBlank()
                || request.getWorkingDayOverride() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Holiday date, name and working day override are required"
            );
        }

        if (request.getDepartmentId() == null) {

            if (holidayRepository.existsByHolidayDateAndDepartmentIsNullAndIdNot(
                    request.getHolidayDate(), holidayId)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "An organization-wide holiday already exists for this date"
                );
            }

        } else {

            if (holidayRepository.existsByHolidayDateAndDepartment_IdAndIdNot(
                    request.getHolidayDate(),
                    request.getDepartmentId(),
                    holidayId)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "A holiday already exists for this department and date"
                );
            }
        }

        if (request.getName().trim().length() > 150) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Holiday name cannot exceed 150 characters"
            );
        }

        Department department = null;

        if (request.getDepartmentId() != null) {
            department = departmentRepository.findById(request.getDepartmentId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Department not found"
                    ));

            if (!Boolean.TRUE.equals(department.getActive())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Cannot assign a holiday to an inactive department"
                );
            }
        }

        holiday.setDepartment(department);
        holiday.setHolidayDate(request.getHolidayDate());
        holiday.setName(request.getName().trim());
        holiday.setDescription(request.getDescription());
        holiday.setWorkingDayOverride(request.getWorkingDayOverride());

        return toResponse(holidayRepository.save(holiday));
    }
    @Transactional(readOnly = true)
    public List<HolidayResponse> getHolidaysByDateRange(
            LocalDate startDate,
            LocalDate endDate,
            Long departmentId
    ) {
        getAuthenticatedUser();

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date are required");
        }

        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date cannot be before start date");
        }

        List<Holiday> holidays;

        if (departmentId != null) {
            holidays = holidayRepository.findHolidaysForDepartment(
                    departmentId, startDate, endDate
            );
        } else {
            holidays = holidayRepository
                    .findAllByHolidayDateBetweenOrderByHolidayDateAsc(
                            startDate, endDate
                    );
        }

        return holidays.stream()
                .map(this::toResponse)
                .toList();
    }
    @Transactional
    public void deleteHoliday(Long holidayId) {

        User currentUser = getAuthenticatedUser();
        validateAdminAccess(currentUser);

        Holiday holiday = holidayRepository.findById(holidayId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Holiday not found"
                ));

        holidayRepository.delete(holiday);
    }

    private User getAuthenticatedUser() {

        String username = SecurityContextHolder.getContext()
                .getAuthentication()
                .getName();

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User account is inactive"
            );
        }

        return user;
    }

    private void validateAdminAccess(User user) {

        boolean isAdmin = userRoleRepository
                .existsByUser_IdAndRoleCode(user.getId(), "ADMIN");

        if (!isAdmin) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only administrators can manage holidays"
            );
        }
    }

    private HolidayResponse toResponse(Holiday holiday) {

        HolidayResponse response = new HolidayResponse();

        response.setId(holiday.getId());
        response.setDepartmentId(
                holiday.getDepartment() != null
                        ? holiday.getDepartment().getId()
                        : null
        );
        response.setDepartmentName(
                holiday.getDepartment() != null
                        ? holiday.getDepartment().getName()
                        : "All Departments"
        );
        response.setHolidayDate(holiday.getHolidayDate());
        response.setName(holiday.getName());
        response.setDescription(holiday.getDescription());
        response.setWorkingDayOverride(holiday.getWorkingDayOverride());
        response.setCreatedBy(holiday.getCreatedBy());
        response.setCreatedAt(holiday.getCreatedAt());

        return response;
    }


    }
