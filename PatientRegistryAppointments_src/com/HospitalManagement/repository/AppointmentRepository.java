package com.HospitalManagement.repository;

import com.HospitalManagement.entity.Appointment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    boolean existsByClinicianUserIdAndStartAtLessThanAndEndAtGreaterThanAndStatusNotIn(
            Long clinicianId,
            LocalDateTime endAt,
            LocalDateTime startAt,
            List<String> excludedStatuses
    );

    boolean existsByClinicianUserIdAndStartAtLessThanAndEndAtGreaterThanAndStatusNotInAndApptIdNot(
            Long clinicianId,
            LocalDateTime endAt,
            LocalDateTime startAt,
            List<String> excludedStatuses,
            Long apptId
    );

    List<Appointment> findByPatientPatientIdOrderByStartAtDesc(Long patientId);

    List<Appointment> findByClinicianUserIdAndStartAtBetweenOrderByStartAtAsc(
            Long clinicianId,
            LocalDateTime from,
            LocalDateTime to
    );
}
