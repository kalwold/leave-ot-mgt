package com.emp.mng.leave.controller;

import com.emp.mng.leave.service.LeaveExpiryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/leave-expiries")
@RequiredArgsConstructor
public class LeaveExpiryController {

    private final LeaveExpiryService leaveExpiryService;

    @PostMapping("/process")
    public ResponseEntity<String> processExpiredLeave() {

        int processedCount =
                leaveExpiryService.processExpiredLeaveAllocations();

        return ResponseEntity.ok(
                "Leave expiry processing completed successfully. "
                        + "Expiry transactions created: "
                        + processedCount
        );
    }
}