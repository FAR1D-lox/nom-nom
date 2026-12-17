package com.nomnom.complaint_service.controller;

import com.nomnom.complaint_service.enums.ComplaintStatus;
import com.nomnom.complaint_service.mapper.RequestAddComplaintDto;
import com.nomnom.complaint_service.mapper.ResponseComplaintDto;
import com.nomnom.complaint_service.mapper.ResponseListComplaintDto;
import com.nomnom.complaint_service.service.ComplaintService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/complaints")
public class ComplaintController {

    private final ComplaintService service;

    @GetMapping("/all")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    public List<ResponseListComplaintDto> getComplaintList(
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = "40") int size,
            @RequestParam(required = false) Set<ComplaintStatus> filter)
    {
        log.info("Called 'showComplaints'");
        return service.getComplaintList(cursor, size, filter);
    }

    @GetMapping("/{complaintId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    public ResponseComplaintDto showComplaint(
            @PathVariable("complaintId") Long complaintId
    ) {
        log.info("Called 'showComplaint'");
        return service.getComplaint(complaintId);
    }

    @PostMapping("/add")
    @PreAuthorize("isAuthenticated() and !hasAnyRole('BANNED', 'REMOVED')")
    public ResponseComplaintDto addComplaint(
            @Valid @RequestBody RequestAddComplaintDto addDto,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        log.info("Called 'addComplaint'");
        Long userId = Long.parseLong(userDetails.getUsername());
        return service.addComplaint(userId, addDto);
    }

    @PatchMapping("/{complaintId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    public void editComplaintStatus(
            @PathVariable("complaintId") Long complaintId,
            @RequestBody ComplaintStatus status
    ) {
        log.info("Called 'editComplaintStatus'");
        service.editComplaintStatus(complaintId, status);
    }
}
