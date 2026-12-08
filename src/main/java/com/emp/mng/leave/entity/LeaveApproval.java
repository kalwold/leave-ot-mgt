package com.emp.mng.leave.entity;

import com.emp.mng.user.entity.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "leave_approvals", schema = "leave_overtime")
public class LeaveApproval {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "leave_request_id", nullable = false)
    private LeaveRequest leaveRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approver_user_id", nullable = false)
    private User approver;

    @Column(name = "approval_step", nullable = false)
    private Integer approvalStep = 1;

    @Column(nullable = false, length = 30)
    private String decision;

    @Column(name = "approved_days", precision = 10, scale = 2)
    private BigDecimal approvedDays;

    @Column(name = "approved_comp_hours", precision = 12, scale = 2)
    private BigDecimal approvedCompHours;

    @Column(columnDefinition = "TEXT")
    private String comments;

    @Column(name = "decided_at", insertable = false, updatable = false)
    private OffsetDateTime decidedAt;


}