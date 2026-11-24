package com.emp.mng.leave.service;

import com.emp.mng.leave.dto.LeaveTypeRequest;
import com.emp.mng.leave.dto.LeaveTypeResponse;
import com.emp.mng.leave.entity.LeaveType;
import com.emp.mng.leave.repository.LeaveTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional
public class LeaveTypeService {

    private final LeaveTypeRepository leaveTypeRepository;

    public LeaveTypeResponse createLeaveType(LeaveTypeRequest request) {

        String code = request.getCode().trim().toUpperCase(Locale.ROOT);

        if (leaveTypeRepository.existsByCode(code)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Leave type code already exists"
            );
        }

        LeaveType leaveType = new LeaveType();

        leaveType.setCode(code);
        leaveType.setName(request.getName().trim());
        leaveType.setBalanceUnit(request.getBalanceUnit().trim().toUpperCase(Locale.ROOT));
        leaveType.setPaid(request.getPaid());
        leaveType.setAllowHalfDay(request.getAllowHalfDay());
        leaveType.setActive(true);

        LeaveType savedLeaveType = leaveTypeRepository.save(leaveType);

        return mapToResponse(savedLeaveType);
    }

    @Transactional(readOnly = true)
    public List<LeaveTypeResponse> getAllLeaveTypes() {

        return leaveTypeRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LeaveTypeResponse> getActiveLeaveTypes() {

        return leaveTypeRepository.findAllByActiveTrue()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public LeaveTypeResponse getLeaveTypeById(Long id) {

        LeaveType leaveType = leaveTypeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Leave type not found"
                ));

        return mapToResponse(leaveType);
    }

    private LeaveTypeResponse mapToResponse(LeaveType leaveType) {

        return new LeaveTypeResponse(
                leaveType.getId(),
                leaveType.getCode(),
                leaveType.getName(),
                leaveType.getBalanceUnit(),
                leaveType.getPaid(),
                leaveType.getAllowHalfDay(),
                leaveType.getActive(),
                leaveType.getCreatedAt()
        );
    }
}
