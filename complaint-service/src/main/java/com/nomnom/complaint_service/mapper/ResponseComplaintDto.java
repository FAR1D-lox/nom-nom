package com.nomnom.complaint_service.mapper;

import com.nomnom.complaint_service.enums.ComplaintType;

import java.util.List;

public record ResponseComplaintDto(
        Long complainedId,
        ComplaintType type,
        List<String> messages,
        Long countComplaints,
        Long recipeId
) {
}
