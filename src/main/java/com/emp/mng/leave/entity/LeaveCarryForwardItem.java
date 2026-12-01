package com.emp.mng.leave.entity;

import com.emp.mng.employee.entity.Employee;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "leave_carry_forward_items", schema = "leave_overtime")
@Getter
@Setter
public class LeaveCarryForwardItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private LeaveCarryForwardBatch batch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_transaction_id", nullable = false)
    private LeaveTransaction sourceTransaction;

    @Column(name = "eligible_days", nullable = false)
    private BigDecimal eligibleDays;

    @Column(name = "carry_forward_days", nullable = false)
    private BigDecimal carryForwardDays;

    @Column(name = "expired_days", nullable = false)
    private BigDecimal expiredDays;

    @Column(name = "new_expiry_date")
    private LocalDate newExpiryDate;

    @Column(name = "created_at",
            insertable = false, updatable = false)
    private OffsetDateTime createdAt;
}