package com.emp.mng.schedule.repository;

import com.emp.mng.schedule.entity.WorkSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface WorkScheduleRepository extends JpaRepository<WorkSchedule, Long> {
    Optional<WorkSchedule> findByDepartment_IdAndActiveTrueAndEffectiveFromLessThanEqualAndEffectiveToGreaterThanEqual(
            Long departmentId,
            LocalDate effectiveFrom,
            LocalDate effectiveTo
    );

    @Query("""
    SELECT s
    FROM WorkSchedule s
    WHERE s.department.id = :departmentId
      AND s.active = true
      AND s.effectiveFrom <= :targetDate
      AND (s.effectiveTo IS NULL OR s.effectiveTo >= :targetDate)
""")
    Optional<WorkSchedule> findApplicableSchedule(
            @Param("departmentId") Long departmentId,
            @Param("targetDate") LocalDate targetDate
    );

    @Query("""
    SELECT CASE WHEN COUNT(s) > 0 THEN true ELSE false END
    FROM WorkSchedule s
    WHERE s.department.id = :departmentId
      AND s.active = true
      AND (:effectiveTo IS NULL OR s.effectiveFrom <= :effectiveTo)
      AND (s.effectiveTo IS NULL OR s.effectiveTo >= :effectiveFrom)
""")
    boolean existsOverlappingSchedule(
            @Param("departmentId") Long departmentId,
            @Param("effectiveFrom") LocalDate effectiveFrom,
            @Param("effectiveTo") LocalDate effectiveTo
    );

    @Query("""
    SELECT CASE WHEN COUNT(ws) > 0 THEN true ELSE false END
    FROM WorkSchedule ws
    WHERE ws.department.id = :departmentId
      AND ws.id <> :scheduleId
      AND ws.active = true
      AND (:effectiveTo IS NULL OR ws.effectiveFrom <= :effectiveTo)
      AND (ws.effectiveTo IS NULL OR ws.effectiveTo >= :effectiveFrom)
""")
    boolean existsOverlappingScheduleExcludingId(
            @Param("departmentId") Long departmentId,
            @Param("effectiveFrom") LocalDate effectiveFrom,
            @Param("effectiveTo") LocalDate effectiveTo,
            @Param("scheduleId") Long scheduleId
    );
}
