package com.nomnom.complaint_service.service;

import com.nomnom.complaint_service.enums.ComplaintStatus;
import com.nomnom.complaint_service.mapper.RequestAddComplaintDto;
import com.nomnom.complaint_service.mapper.ResponseComplaintDto;
import com.nomnom.complaint_service.mapper.ResponseListComplaintDto;

import java.util.List;
import java.util.Set;

public interface ComplaintService {

    List<ResponseListComplaintDto> getComplaintList(Long cursor, int size, Set<ComplaintStatus> filter);

    ResponseComplaintDto getComplaint(Long complaintId);

    ResponseComplaintDto addComplaint(Long userId, RequestAddComplaintDto addDto);

    void editComplaintStatus(Long complaintId, ComplaintStatus newStatus);

}
