package com.nomnom.complaint_service.mapper;

import com.nomnom.complaint_service.enums.ComplaintType;

public record RequestAddComplaintDto(
        Long complainedId,
        ComplaintType type,
        String message
) {
}
