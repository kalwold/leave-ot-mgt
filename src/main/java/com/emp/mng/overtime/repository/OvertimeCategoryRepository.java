package com.emp.mng.overtime.repository;

import com.emp.mng.overtime.entity.OvertimeCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OvertimeCategoryRepository extends JpaRepository<OvertimeCategory, Long> {

    Optional<OvertimeCategory> findByCodeAndActiveTrue(String code);
}
