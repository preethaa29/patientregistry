package com.HospitalManagement.responsedto;

import java.time.LocalDateTime;

public record AppointmentResponseDto(
        Long apptId,
        Long patientId,
        String patientMrn,
        String patientName,
        Long clinicianId,
        String clinicianName,
        String department,
        String serviceType,
        LocalDateTime startAt,
        LocalDateTime endAt,
        String status,
        Long createdById,
        String createdByName,
        LocalDateTime createdAt
) {
}
