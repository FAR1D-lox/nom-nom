package com.nomnom.complaint_service.mapper;

import com.nomnom.complaint_service.enums.ComplaintStatus;
import com.nomnom.complaint_service.enums.ComplaintType;

public record ResponseListComplaintDto(
        Long id,
        Long complainedId,
        ComplaintType type,
        ComplaintStatus status,
        Long countComplaints
) {
}
