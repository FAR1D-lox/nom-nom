package com.nomnom.complaint_service;

import com.nomnom.complaint_service.client.ComplaintTargetClient;
import com.nomnom.complaint_service.enums.ComplaintStatus;
import com.nomnom.complaint_service.enums.ComplaintType;
import com.nomnom.complaint_service.mapper.RequestAddComplaintDto;
import com.nomnom.complaint_service.mapper.ResponseComplaintDto;
import com.nomnom.complaint_service.mapper.ResponseListComplaintDto;
import com.nomnom.complaint_service.service.ComplaintService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@SpringBootTest
@Transactional
class ComplaintServiceIntegrationTest {

    @Autowired
    private ComplaintService service;

    @MockitoBean
    private ComplaintTargetClient complaintTargetClient;

    @Test
    void groupsByTargetAndTypeAndPaginatesByTheFirstReportId() {
        for (ComplaintType type : ComplaintType.values()) {
            when(complaintTargetClient.findComplaintRecipeId(type, 42L)).thenReturn(type == ComplaintType.BAD_COMMENT ? 7L : 42L);
        }
        service.addComplaint(1L, new RequestAddComplaintDto(42L, ComplaintType.BAD_RECIPE, "First report"));
        service.addComplaint(2L, new RequestAddComplaintDto(42L, ComplaintType.BAD_COMMENT, "Different target type"));
        ResponseComplaintDto added = service.addComplaint(3L,
                new RequestAddComplaintDto(42L, ComplaintType.BAD_RECIPE, "Second report"));
        service.addComplaint(4L, new RequestAddComplaintDto(42L, ComplaintType.RECIPE_STOLEN, "Stolen recipe"));

        assertEquals(List.of("Second report"), added.messages());
        ResponseListComplaintDto first = service.getComplaintList(null, 1, null).getFirst();
        ResponseListComplaintDto second = service.getComplaintList(first.id(), 1, null).getFirst();
        ResponseListComplaintDto third = service.getComplaintList(second.id(), 1, null).getFirst();

        assertTrue(first.id() < second.id());
        assertEquals(ComplaintType.BAD_RECIPE, first.type());
        assertEquals(2L, first.countComplaints());
        assertEquals(ComplaintType.BAD_COMMENT, second.type());
        assertEquals(ComplaintType.RECIPE_STOLEN, third.type());
        assertTrue(service.getComplaintList(third.id(), 1, null).isEmpty());
        assertEquals(new ResponseComplaintDto(42L, ComplaintType.BAD_RECIPE,
                List.of("First report", "Second report", "Stolen recipe"), 3L, 42L), service.getComplaint(first.id()));
        assertEquals(List.of("Different target type"), service.getComplaint(second.id()).messages());

        service.editComplaintStatus(first.id(), ComplaintStatus.RESOLVED);
        assertEquals(List.of(first.id(), third.id()), service.getComplaintList(null, 40, Set.of(ComplaintStatus.RESOLVED))
                .stream().map(ResponseListComplaintDto::id).toList());
        assertEquals(List.of(second.id()), service.getComplaintList(null, 40, Set.of(ComplaintStatus.PENDING))
                .stream().map(ResponseListComplaintDto::id).toList());
    }
}
