package com.emp.mng.leave.controller;

import com.emp.mng.leave.dto.LeaveTransactionResponse;
import com.emp.mng.leave.service.LeaveTransactionHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/leave-transactions")
public class LeaveTransactionHistoryController {
    private final LeaveTransactionHistoryService
            leaveTransactionHistoryService;

    @GetMapping("/history")
    public List<LeaveTransactionResponse> getTransactionHistory() {
        return leaveTransactionHistoryService.getTransactionHistory();
    }
}
