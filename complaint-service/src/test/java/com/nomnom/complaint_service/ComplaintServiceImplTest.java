package com.nomnom.complaint_service;

import com.nomnom.complaint_service.client.ComplaintTargetClient;
import com.nomnom.complaint_service.entity.ComplaintEntity;
import com.nomnom.complaint_service.enums.ComplaintStatus;
import com.nomnom.complaint_service.enums.ComplaintType;
import com.nomnom.complaint_service.exception.ComplaintNotFoundException;
import com.nomnom.complaint_service.exception.InvalidComplaintException;
import com.nomnom.complaint_service.exception.InvalidComplaintPageSizeException;
import com.nomnom.complaint_service.mapper.ComplaintMapperImpl;
import com.nomnom.complaint_service.mapper.RequestAddComplaintDto;
import com.nomnom.complaint_service.mapper.ResponseComplaintDto;
import com.nomnom.complaint_service.mapper.ResponseListComplaintDto;
import com.nomnom.complaint_service.repository.ComplaintRepository;
import com.nomnom.complaint_service.repository.ComplaintRepository.ComplaintGroup;
import com.nomnom.complaint_service.service.impl.ComplaintServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static com.nomnom.complaint_service.enums.ComplaintStatus.PENDING;
import static com.nomnom.complaint_service.enums.ComplaintStatus.RESOLVED;
import static com.nomnom.complaint_service.enums.ComplaintType.BAD_COMMENT;
import static com.nomnom.complaint_service.enums.ComplaintType.BAD_RECIPE;
import static com.nomnom.complaint_service.enums.ComplaintType.RECIPE_STOLEN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComplaintServiceImplTest {

    private static final long ID = 7L;
    private static final long TARGET_ID = 42L;
    private static final long USER_ID = 3L;
    private static final Set<ComplaintType> RECIPE_TYPES = Set.of(BAD_RECIPE, RECIPE_STOLEN);

    @Mock
    private ComplaintRepository repository;

    @Mock
    private ComplaintGroup group;

    @Mock
    private ComplaintTargetClient complaintTargetClient;

    private ComplaintServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ComplaintServiceImpl(repository, new ComplaintMapperImpl(), complaintTargetClient);
    }

    @Test
    void mapsTheFirstPageWithAllStatusesWhenFilterIsAbsent() {
        when(repository.findGroupsAfter(0L, EnumSet.allOf(ComplaintStatus.class), PageRequest.ofSize(100)))
                .thenReturn(List.of(group));
        when(group.getId()).thenReturn(ID);
        when(group.getComplainedId()).thenReturn(TARGET_ID);
        when(group.getType()).thenReturn(BAD_RECIPE);
        when(group.getStatus()).thenReturn(PENDING);
        when(group.getCountComplaints()).thenReturn(2L);

        assertEquals(List.of(new ResponseListComplaintDto(ID, TARGET_ID, BAD_RECIPE, PENDING, 2L)),
                service.getComplaintList(null, 100, null));
    }

    @Test
    void treatsAnEmptyFilterAsAllStatuses() {
        assertTrue(service.getComplaintList(ID, 1, Set.of()).isEmpty());

        verify(repository).findGroupsAfter(ID, EnumSet.allOf(ComplaintStatus.class), PageRequest.ofSize(1));
    }

    @Test
    void forwardsCursorAndExplicitFilter() {
        service.getComplaintList(ID, 40, Set.of(RESOLVED));

        verify(repository).findGroupsAfter(ID, Set.of(RESOLVED), PageRequest.ofSize(40));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 101})
    void rejectsPageSizesOutsideTheAllowedRange(int size) {
        assertThrows(InvalidComplaintPageSizeException.class, () -> service.getComplaintList(null, size, null));

        verifyNoInteractions(repository);
    }

    @Test
    void returnsMessagesInRepositoryOrderAndCountsReportsWithoutMessages() {
        ComplaintEntity first = complaint(BAD_RECIPE, "First report");
        when(repository.findById(ID)).thenReturn(Optional.of(first));
        when(repository.findAllByComplainedIdAndTypeInOrderByIdAsc(TARGET_ID, RECIPE_TYPES))
                .thenReturn(List.of(first, complaint(BAD_RECIPE, null), complaint(RECIPE_STOLEN, "Second report")));

        assertEquals(new ResponseComplaintDto(TARGET_ID, BAD_RECIPE, List.of("First report", "Second report"), 3L, TARGET_ID),
                service.getComplaint(ID));
    }

    @Test
    void rejectsReadingAMissingComplaint() {
        when(repository.findById(ID)).thenReturn(Optional.empty());

        assertThrows(ComplaintNotFoundException.class, () -> service.getComplaint(ID));
    }

    @ParameterizedTest
    @MethodSource("validMessages")
    void savesAComplaintWithItsAuthorAndPendingStatus(String message) {
        when(complaintTargetClient.findComplaintRecipeId(BAD_COMMENT, TARGET_ID)).thenReturn(7L);
        when(repository.save(any(ComplaintEntity.class))).thenReturn(complaint(BAD_COMMENT, message));

        ResponseComplaintDto response = service.addComplaint(USER_ID,
                new RequestAddComplaintDto(TARGET_ID, BAD_COMMENT, message));

        ArgumentCaptor<ComplaintEntity> captor = ArgumentCaptor.forClass(ComplaintEntity.class);
        verify(repository).save(captor.capture());
        ComplaintEntity submitted = captor.getValue();
        assertNull(submitted.getId());
        assertEquals(USER_ID, submitted.getUserId());
        assertEquals(TARGET_ID, submitted.getComplainedId());
        assertEquals(BAD_COMMENT, submitted.getType());
        assertEquals(PENDING, submitted.getStatus());
        assertEquals(message, submitted.getMessage());
        assertEquals(new ResponseComplaintDto(TARGET_ID, BAD_COMMENT,
                message == null ? List.of() : List.of(message), 1L, 7L), response);
    }

    @ParameterizedTest
    @NullSource
    @MethodSource("invalidRequests")
    void rejectsMissingFieldsAndAnOverlongMessage(RequestAddComplaintDto request) {
        assertThrows(InvalidComplaintException.class, () -> service.addComplaint(USER_ID, request));

        verifyNoInteractions(repository);
    }

    @ParameterizedTest
    @EnumSource(ComplaintType.class)
    void rejectsUnavailableComplaintTargets(ComplaintType type) {
        assertThrows(InvalidComplaintException.class,
                () -> service.addComplaint(USER_ID, new RequestAddComplaintDto(TARGET_ID, type, "Report")));

        verify(complaintTargetClient).findComplaintRecipeId(type, TARGET_ID);
        verifyNoInteractions(repository);
    }

    @ParameterizedTest
    @EnumSource(value = ComplaintType.class, names = {"BAD_RECIPE", "RECIPE_STOLEN"})
    void updatesBothReportTypesForARecipe(ComplaintType type) {
        when(repository.findById(ID)).thenReturn(Optional.of(complaint(type, null)));

        service.editComplaintStatus(ID, RESOLVED);

        verify(repository).updateTargetStatus(TARGET_ID, RECIPE_TYPES, RESOLVED);
    }

    @Test
    void updatesOnlyCommentReportsForAComment() {
        when(repository.findById(ID)).thenReturn(Optional.of(complaint(BAD_COMMENT, null)));

        service.editComplaintStatus(ID, RESOLVED);

        verify(repository).updateTargetStatus(TARGET_ID, Set.of(BAD_COMMENT), RESOLVED);
    }

    @Test
    void rejectsUpdatingAMissingComplaint() {
        when(repository.findById(ID)).thenReturn(Optional.empty());

        assertThrows(ComplaintNotFoundException.class, () -> service.editComplaintStatus(ID, RESOLVED));
    }

    @Test
    void rejectsANullStatusBeforeLoadingTheComplaint() {
        assertThrows(InvalidComplaintException.class, () -> service.editComplaintStatus(ID, null));

        verifyNoInteractions(repository);
    }

    private static Stream<String> validMessages() {
        return Stream.of("🍋".repeat(255));
    }

    private static Stream<RequestAddComplaintDto> invalidRequests() {
        return Stream.of(
                new RequestAddComplaintDto(null, BAD_RECIPE, null),
                new RequestAddComplaintDto(TARGET_ID, null, null),
                new RequestAddComplaintDto(TARGET_ID, BAD_RECIPE, null),
                new RequestAddComplaintDto(TARGET_ID, BAD_RECIPE, " "),
                new RequestAddComplaintDto(TARGET_ID, BAD_RECIPE, "🍋".repeat(256))
        );
    }

    private static ComplaintEntity complaint(ComplaintType type, String message) {
        return new ComplaintEntity(ID, USER_ID, TARGET_ID, null, type, PENDING, message, null);
    }
}
