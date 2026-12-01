package com.emp.mng.leave.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Entity
@Table(name = "leave_transaction_allocations", schema = "leave_overtime")
@Setter
@Getter
public class LeaveTransactionAllocation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usage_transaction_id", nullable = false)
    private LeaveTransaction usageTransaction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "accrual_transaction_id", nullable = false)
    private LeaveTransaction accrualTransaction;

    @Column(name = "allocated_days", nullable = false)
    private BigDecimal allocatedDays;

    @Column(name = "created_at", nullable = false,
            insertable = false, updatable = false)
    private OffsetDateTime createdAt;

}
