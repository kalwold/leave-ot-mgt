package com.emp.mng.schedule.repository;

import com.emp.mng.schedule.entity.WorkScheduleDay;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkScheduleDayRepository extends JpaRepository<WorkScheduleDay, Long> {

    List<WorkScheduleDay> findAllBySchedule_Id(Long scheduleId);

    Optional<WorkScheduleDay> findBySchedule_IdAndIsoWeekday(
            Long scheduleId,
            Short isoWeekday
    );

    void deleteAllBySchedule_Id(Long scheduleId);

}
