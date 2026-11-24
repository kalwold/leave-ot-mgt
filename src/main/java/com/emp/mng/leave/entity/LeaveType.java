package com.emp.mng.leave.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

@Entity
@Table(name = "leave_types", schema = "leave_overtime")
@Getter
@Setter
@NoArgsConstructor
public class LeaveType {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30, unique = true)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "balance_unit", nullable = false, length = 10)
    private String balanceUnit;

    @Column(name = "is_paid", nullable = false)
    private Boolean paid;

    @Column(name = "allow_half_day", nullable = false)
    private Boolean allowHalfDay;

    @Column(name = "is_active", nullable = false)
    private Boolean active;

    @Column(name = "created_at", nullable = false,  insertable = false, updatable = false)
    private OffsetDateTime createdAt;
}
