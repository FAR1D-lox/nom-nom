package com.nomnom.proposal_service.repository;

import com.nomnom.proposal_service.entity.ProposalEntity;
import com.nomnom.proposal_service.enums.ProposalStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Set;

public interface ProposalRepository extends JpaRepository<ProposalEntity, Long> {

    List<ProposalEntity> findAllByOrderByIdAsc(Pageable pageable);

    List<ProposalEntity> findByIdGreaterThanOrderByIdAsc(Long cursor, Pageable pageable);

    List<ProposalEntity> findByStatusInOrderByIdAsc(Set<ProposalStatus> statuses, Pageable pageable);

    List<ProposalEntity> findByStatusInAndIdGreaterThanOrderByIdAsc(
            Set<ProposalStatus> statuses, Long cursor, Pageable pageable);
}
