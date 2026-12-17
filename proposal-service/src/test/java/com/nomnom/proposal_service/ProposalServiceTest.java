package com.nomnom.proposal_service;

import com.nomnom.proposal_service.entity.ProposalEntity;
import com.nomnom.proposal_service.enums.ProposalStatus;
import com.nomnom.proposal_service.exception.InvalidProposalException;
import com.nomnom.proposal_service.exception.InvalidProposalPageSizeException;
import com.nomnom.proposal_service.exception.ProposalNotFoundException;
import com.nomnom.proposal_service.mapper.ProposalMapperImpl;
import com.nomnom.proposal_service.mapper.RequestAddProposalDto;
import com.nomnom.proposal_service.mapper.ResponseListProposalDto;
import com.nomnom.proposal_service.mapper.ResponseProposalDto;
import com.nomnom.proposal_service.repository.ProposalRepository;
import com.nomnom.proposal_service.service.impl.ProposalServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProposalServiceTest {

    private static final long PROPOSAL_ID = 10L;
    private static final long USER_ID = 3L;
    private static final String TITLE = "Add cardamom";
    private static final String DESCRIPTION = "Cardamom is used in baking";
    private static final Instant PROPOSED_AT = Instant.parse("2026-01-01T10:00:00Z");

    @Mock
    private ProposalRepository repository;

    private ProposalServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ProposalServiceImpl(repository, new ProposalMapperImpl());
    }

    @Test
    void mapsTheFirstPageWithoutAFilterInRepositoryOrder() {
        ProposalEntity first = proposal(1L, ProposalStatus.PENDING);
        ProposalEntity second = proposal(2L, ProposalStatus.RESOLVED);
        when(repository.findAllByOrderByIdAsc(PageRequest.of(0, 100))).thenReturn(List.of(first, second));

        assertEquals(List.of(
                new ResponseListProposalDto(1L, TITLE, ProposalStatus.PENDING, PROPOSED_AT),
                new ResponseListProposalDto(2L, TITLE, ProposalStatus.RESOLVED, PROPOSED_AT)
        ), service.getProposalList(null, 100, null));
    }

    @Test
    void treatsAnEmptyFilterAsUnfilteredWhenUsingACursor() {
        when(repository.findByIdGreaterThanOrderByIdAsc(PROPOSAL_ID, PageRequest.of(0, 1)))
                .thenReturn(List.of(proposal(11L, ProposalStatus.REJECTED)));

        assertEquals(List.of(new ResponseListProposalDto(11L, TITLE, ProposalStatus.REJECTED, PROPOSED_AT)),
                service.getProposalList(PROPOSAL_ID, 1, Set.of()));
    }

    @Test
    void passesTheStatusFilterToTheRepositoryOnTheFirstPage() {
        Set<ProposalStatus> statuses = Set.of(ProposalStatus.PENDING, ProposalStatus.REJECTED);
        when(repository.findByStatusInOrderByIdAsc(statuses, PageRequest.of(0, 40)))
                .thenReturn(List.of(proposal(PROPOSAL_ID, ProposalStatus.REJECTED)));

        assertEquals(List.of(new ResponseListProposalDto(PROPOSAL_ID, TITLE, ProposalStatus.REJECTED, PROPOSED_AT)),
                service.getProposalList(null, 40, statuses));
    }

    @Test
    void passesBothCursorAndFilterToTheRepositoryAndReturnsAnEmptyPageWhenExhausted() {
        Set<ProposalStatus> statuses = Set.of(ProposalStatus.RESOLVED);
        when(repository.findByStatusInAndIdGreaterThanOrderByIdAsc(statuses, PROPOSAL_ID, PageRequest.of(0, 40)))
                .thenReturn(List.of());

        assertTrue(service.getProposalList(PROPOSAL_ID, 40, statuses).isEmpty());
        verify(repository).findByStatusInAndIdGreaterThanOrderByIdAsc(statuses, PROPOSAL_ID, PageRequest.of(0, 40));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 101})
    void rejectsPageSizesOutsideTheAllowedRange(int size) {
        assertThrows(InvalidProposalPageSizeException.class, () -> service.getProposalList(null, size, null));

        verifyNoInteractions(repository);
    }

    @Test
    void returnsTheFullProposalById() {
        when(repository.findById(PROPOSAL_ID)).thenReturn(Optional.of(proposal(PROPOSAL_ID, ProposalStatus.RESOLVED)));

        assertEquals(new ResponseProposalDto(PROPOSAL_ID, USER_ID, TITLE, DESCRIPTION, ProposalStatus.RESOLVED,
                PROPOSED_AT), service.getProposal(PROPOSAL_ID));
    }

    @Test
    void rejectsReadingAMissingProposal() {
        when(repository.findById(PROPOSAL_ID)).thenReturn(Optional.empty());

        assertThrows(ProposalNotFoundException.class, () -> service.getProposal(PROPOSAL_ID));
    }

    @Test
    void savesTheProposalWithItsAuthorAndPendingStatusAndMapsTheSavedEntity() {
        when(repository.save(any(ProposalEntity.class))).thenReturn(proposal(PROPOSAL_ID, ProposalStatus.PENDING));

        ResponseProposalDto response = service.addProposal(USER_ID, new RequestAddProposalDto(TITLE, DESCRIPTION));

        ArgumentCaptor<ProposalEntity> captor = ArgumentCaptor.forClass(ProposalEntity.class);
        verify(repository).save(captor.capture());
        ProposalEntity saved = captor.getValue();
        assertAll(
                () -> assertNull(saved.getId()),
                () -> assertEquals(USER_ID, saved.getUserId()),
                () -> assertEquals(TITLE, saved.getTitle()),
                () -> assertEquals(DESCRIPTION, saved.getDescription()),
                () -> assertEquals(ProposalStatus.PENDING, saved.getStatus()),
                () -> assertEquals(new ResponseProposalDto(PROPOSAL_ID, USER_ID, TITLE, DESCRIPTION,
                        ProposalStatus.PENDING, PROPOSED_AT), response)
        );
    }

    @ParameterizedTest
    @NullSource
    @MethodSource("invalidProposalFields")
    void rejectsProposalsWithoutATitleOrDescription(RequestAddProposalDto request) {
        assertThrows(InvalidProposalException.class, () -> service.addProposal(USER_ID, request));

        verifyNoInteractions(repository);
    }

    @Test
    void updatesTheStatusOfAnExistingProposal() {
        ProposalEntity existing = proposal(PROPOSAL_ID, ProposalStatus.PENDING);
        when(repository.findById(PROPOSAL_ID)).thenReturn(Optional.of(existing));

        service.editProposalStatus(PROPOSAL_ID, ProposalStatus.RESOLVED);

        assertEquals(ProposalStatus.RESOLVED, existing.getStatus());
    }

    @Test
    void rejectsUpdatingAMissingProposal() {
        when(repository.findById(PROPOSAL_ID)).thenReturn(Optional.empty());

        assertThrows(ProposalNotFoundException.class,
                () -> service.editProposalStatus(PROPOSAL_ID, ProposalStatus.REJECTED));
    }

    @Test
    void rejectsANullStatusBeforeLoadingTheProposal() {
        assertThrows(InvalidProposalException.class, () -> service.editProposalStatus(PROPOSAL_ID, null));

        verifyNoInteractions(repository);
    }

    private static Stream<RequestAddProposalDto> invalidProposalFields() {
        return Stream.of(
                new RequestAddProposalDto(null, DESCRIPTION),
                new RequestAddProposalDto(" ", DESCRIPTION),
                new RequestAddProposalDto(TITLE, null),
                new RequestAddProposalDto(TITLE, "\t")
        );
    }

    private static ProposalEntity proposal(long id, ProposalStatus status) {
        return new ProposalEntity(id, USER_ID, TITLE, DESCRIPTION, status, PROPOSED_AT);
    }
}
