package com.nomnom.complaint_service.mapper;

import com.nomnom.complaint_service.enums.ComplaintType;
import jakarta.validation.constraints.NotBlank;

public record RequestAddComplaintDto(
        Long complainedId,
        ComplaintType type,
        @NotBlank String message
) {
}
