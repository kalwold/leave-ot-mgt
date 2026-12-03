package com.emp.mng.leave.controller;

import com.emp.mng.leave.dto.LeaveCarryForwardBatchResponse;
import com.emp.mng.leave.service.LeaveCarryForwardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/leave-carry-forwards")
@RequiredArgsConstructor
public class LeaveCarryForwardController {

    private final LeaveCarryForwardService carryForwardService;

    // Create a draft carry-forward batch.
    @PostMapping("/drafts")
    public ResponseEntity<CreateDraftResponse> createDraft(
            @RequestBody CreateDraftRequest request) {

        Long batchId = carryForwardService.createDraft(
                request.leaveYearStart(),
                request.leaveYearEnd()
        );

        return ResponseEntity.ok(
                new CreateDraftResponse(
                        batchId,
                        "Carry-forward draft created successfully"
                )
        );
    }

    // View draft details before confirmation.
    @GetMapping("/{batchId}")
    public ResponseEntity<LeaveCarryForwardBatchResponse> getBatch(
            @PathVariable Long batchId) {

        return ResponseEntity.ok(
                carryForwardService.getBatch(batchId)
        );
    }

    // Confirm a draft and create ledger transactions.
    @PostMapping("/{batchId}/confirm")
    public ResponseEntity<ConfirmResponse> confirmDraft(
            @PathVariable Long batchId) {

        int transactionCount =
                carryForwardService.confirmDraft(batchId);

        return ResponseEntity.ok(
                new ConfirmResponse(
                        batchId,
                        transactionCount,
                        "Carry-forward batch confirmed successfully"
                )
        );
    }

    public record CreateDraftRequest(
            LocalDate leaveYearStart,
            LocalDate leaveYearEnd
    ) {}

    public record CreateDraftResponse(
            Long batchId,
            String message
    ) {}

    public record ConfirmResponse(
            Long batchId,
            int transactionCount,
            String message
    ) {}
}