package com.emp.mng.schedule.repository;

import com.emp.mng.schedule.entity.Holiday;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface HolidayRepository extends JpaRepository<Holiday, Long> {
    @Query("""
        SELECT h
        FROM Holiday h
        WHERE h.holidayDate BETWEEN :startDate AND :endDate
          AND (
              h.department IS NULL
              OR h.department.id = :departmentId
          )
    """)
    List<Holiday> findApplicableHolidays(
            @Param("departmentId") Long departmentId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    boolean existsByHolidayDateAndDepartmentIsNull(LocalDate holidayDate);

    boolean existsByHolidayDateAndDepartment_Id(
            LocalDate holidayDate,
            Long departmentId
    );

    boolean existsByHolidayDateAndDepartmentIsNullAndIdNot(
            LocalDate holidayDate,
            Long id
    );

    boolean existsByHolidayDateAndDepartment_IdAndIdNot(
            LocalDate holidayDate,
            Long departmentId,
            Long id
    );
    List<Holiday> findAllByHolidayDateBetweenOrderByHolidayDateAsc(
            LocalDate startDate,
            LocalDate endDate
    );

    @Query("""
    SELECT h
    FROM Holiday h
    WHERE h.holidayDate BETWEEN :startDate AND :endDate
      AND (
          h.department IS NULL
          OR h.department.id = :departmentId
      )
    ORDER BY h.holidayDate ASC
""")
    List<Holiday> findHolidaysForDepartment(
            @Param("departmentId") Long departmentId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
}
