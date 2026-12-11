package com.nomnom.complaint_service.repository;

import com.nomnom.complaint_service.entity.ComplaintEntity;
import com.nomnom.complaint_service.enums.ComplaintStatus;
import com.nomnom.complaint_service.enums.ComplaintType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Set;

public interface ComplaintRepository extends JpaRepository<ComplaintEntity, Long> {

    @Query("""
            select min(report.id) as id, report.complainedId as complainedId,
                   report.type as type, latest.status as status, count(report) as countComplaints
            from ComplaintEntity latest, ComplaintEntity report
            where latest.complainedId = report.complainedId and latest.type = report.type
              and latest.id = (select max(other.id) from ComplaintEntity other
                               where other.complainedId = latest.complainedId and other.type = latest.type)
              and latest.status in :statuses
            group by report.complainedId, report.type, latest.status
            having min(report.id) > :cursor
            order by min(report.id) asc
            """)
    List<ComplaintGroup> findGroupsAfter(@Param("cursor") long cursor,
                                         @Param("statuses") Set<ComplaintStatus> statuses, Pageable pageable);

    List<ComplaintEntity> findAllByComplainedIdAndTypeInOrderByIdAsc(
            Long complainedId, Set<ComplaintType> types);

    @Modifying
    @Query("""
            update ComplaintEntity report set report.status = :status
            where report.complainedId = :complainedId and report.type in :types
            """)
    void updateTargetStatus(@Param("complainedId") Long complainedId, @Param("types") Set<ComplaintType> types,
                            @Param("status") ComplaintStatus status);

    interface ComplaintGroup {
        Long getId();
        Long getComplainedId();
        ComplaintType getType();
        ComplaintStatus getStatus();
        Long getCountComplaints();
    }
}
