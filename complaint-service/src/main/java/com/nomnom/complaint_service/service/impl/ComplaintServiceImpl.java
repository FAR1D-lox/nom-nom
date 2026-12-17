package com.nomnom.complaint_service.service.impl;

import com.nomnom.complaint_service.client.ComplaintTargetClient;
import com.nomnom.complaint_service.entity.ComplaintEntity;
import com.nomnom.complaint_service.enums.ComplaintStatus;
import com.nomnom.complaint_service.enums.ComplaintType;
import com.nomnom.complaint_service.exception.ComplaintNotFoundException;
import com.nomnom.complaint_service.exception.InvalidComplaintException;
import com.nomnom.complaint_service.exception.InvalidComplaintPageSizeException;
import com.nomnom.complaint_service.mapper.ComplaintMapper;
import com.nomnom.complaint_service.mapper.RequestAddComplaintDto;
import com.nomnom.complaint_service.mapper.ResponseComplaintDto;
import com.nomnom.complaint_service.mapper.ResponseListComplaintDto;
import com.nomnom.complaint_service.repository.ComplaintRepository;
import com.nomnom.complaint_service.service.ComplaintService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ComplaintServiceImpl implements ComplaintService {

    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 100;

    private final ComplaintRepository complaintRepository;
    private final ComplaintMapper complaintMapper;
    private final ComplaintTargetClient complaintTargetClient;

    @Override
    @Transactional(readOnly = true)
    public List<ResponseListComplaintDto> getComplaintList(Long cursor, int size, Set<ComplaintStatus> filter) {
        if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
            throw new InvalidComplaintPageSizeException(
                    "Size must be between " + MIN_PAGE_SIZE + " and " + MAX_PAGE_SIZE);
        }

        Set<ComplaintStatus> statuses = filter == null || filter.isEmpty()
                ? EnumSet.allOf(ComplaintStatus.class) : filter;
        return complaintRepository.findGroupsAfter(cursor == null ? 0L : cursor, statuses, PageRequest.ofSize(size))
                .stream().map(complaintMapper::fromGroupToListResponseDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ResponseComplaintDto getComplaint(Long complaintId) {
        ComplaintEntity complaint = findComplaint(complaintId);
        List<ComplaintEntity> reports = complaintRepository.findAllByComplainedIdAndTypeInOrderByIdAsc(
                complaint.getComplainedId(), typesForTarget(complaint.getType()));
        List<String> messages = reports.stream().map(ComplaintEntity::getMessage).filter(Objects::nonNull).toList();
        Long recipeId = complaint.getType() == ComplaintType.BAD_COMMENT
                ? complaint.getRecipeId() : complaint.getComplainedId();
        return complaintMapper.fromEntityToResponseDto(complaint, messages, (long) reports.size(), recipeId);
    }

    @Override
    @Transactional
    public ResponseComplaintDto addComplaint(Long userId, RequestAddComplaintDto addDto) {
        if (addDto == null || addDto.complainedId() == null || addDto.type() == null) {
            throw new InvalidComplaintException("Complained ID and type are required");
        }
        if (addDto.complainedId() <= 0) {
            throw new InvalidComplaintException("Complained ID must be positive");
        }
        if (addDto.message() == null || addDto.message().isBlank()) {
            throw new InvalidComplaintException("Message is required");
        }
        if (addDto.message().codePointCount(0, addDto.message().length()) > 255) {
            throw new InvalidComplaintException("Message must be at most 255 characters");
        }

        Long recipeId = complaintTargetClient.findComplaintRecipeId(addDto.type(), addDto.complainedId());
        if (recipeId == null || recipeId <= 0) {
            throw new InvalidComplaintException("Complaint target is not available");
        }

        ComplaintEntity complaint = complaintMapper.fromAddDtoToEntity(addDto, userId);
        complaint.setRecipeId(recipeId);
        complaint.setStatus(ComplaintStatus.PENDING);
        ComplaintEntity saved = complaintRepository.save(complaint);
        List<String> messages = saved.getMessage() == null ? List.of() : List.of(saved.getMessage());
        return complaintMapper.fromEntityToResponseDto(saved, messages, 1L, recipeId);
    }

    @Override
    @Transactional
    public void editComplaintStatus(Long complaintId, ComplaintStatus newStatus) {
        if (newStatus == null) {
            throw new InvalidComplaintException("Status is required");
        }

        ComplaintEntity complaint = findComplaint(complaintId);
        complaintRepository.updateTargetStatus(
                complaint.getComplainedId(), typesForTarget(complaint.getType()), newStatus);
    }

    private Set<ComplaintType> typesForTarget(ComplaintType type) {
        return switch (type) {
            case BAD_RECIPE, RECIPE_STOLEN -> EnumSet.of(ComplaintType.BAD_RECIPE, ComplaintType.RECIPE_STOLEN);
            case BAD_COMMENT -> EnumSet.of(ComplaintType.BAD_COMMENT);
        };
    }

    private ComplaintEntity findComplaint(Long complaintId) {
        return complaintRepository.findById(complaintId)
                .orElseThrow(() -> new ComplaintNotFoundException("Complaint with id = " + complaintId + " not found"));
    }
}
