package com.HospitalManagement.service;

import com.HospitalManagement.entity.Appointment;
import com.HospitalManagement.entity.Patient;
import com.HospitalManagement.entity.User;
import com.HospitalManagement.repository.AppointmentRepository;
import com.HospitalManagement.repository.PatientRepository;
import com.HospitalManagement.repository.UserRepository;
import com.HospitalManagement.requestdto.AppointmentRequestDto;
import com.HospitalManagement.responsedto.AppointmentResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppointmentService {

    private static final String SCHEDULED = "SCHEDULED";
    private static final List<String> NON_BLOCKING_STATUSES = List.of("CANCELLED", "NO_SHOW");

    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final UserRepository userRepository;

    public List<AppointmentResponseDto> getAllAppointments() {
        return appointmentRepository.findAll()
                .stream()
                .map(this::toResponseDto)
                .toList();
    }

    public AppointmentResponseDto getAppointmentById(Long id) {
        return toResponseDto(findAppointment(id));
    }

    public List<AppointmentResponseDto> getAppointmentsByPatient(Long patientId) {
        return appointmentRepository.findByPatientPatientIdOrderByStartAtDesc(patientId)
                .stream()
                .map(this::toResponseDto)
                .toList();
    }

    public List<AppointmentResponseDto> getClinicianAppointments(Long clinicianId, LocalDateTime from, LocalDateTime to) {
        if (!from.isBefore(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "from must be before to");
        }

        return appointmentRepository.findByClinicianUserIdAndStartAtBetweenOrderByStartAtAsc(clinicianId, from, to)
                .stream()
                .map(this::toResponseDto)
                .toList();
    }

    @Transactional
    public AppointmentResponseDto createAppointment(AppointmentRequestDto request) {
        validateTimeRange(request.startAt(), request.endAt());
        ensureClinicianAvailable(request.clinicianId(), request.startAt(), request.endAt(), null);

        Appointment appointment = new Appointment();
        mapRequestToEntity(request, appointment);
        appointment.setStatus(resolveStatus(request.status(), SCHEDULED));

        return toResponseDto(appointmentRepository.save(appointment));
    }

    @Transactional
    public AppointmentResponseDto updateAppointment(Long id, AppointmentRequestDto request) {
        validateTimeRange(request.startAt(), request.endAt());

        Appointment appointment = findAppointment(id);
        boolean slotChanged = !appointment.getClinician().getUserId().equals(request.clinicianId())
                || !appointment.getStartAt().equals(request.startAt())
                || !appointment.getEndAt().equals(request.endAt());

        if (slotChanged) {
            ensureClinicianAvailable(request.clinicianId(), request.startAt(), request.endAt(), id);
        }

        mapRequestToEntity(request, appointment);
        appointment.setStatus(resolveStatus(request.status(), appointment.getStatus()));

        return toResponseDto(appointmentRepository.save(appointment));
    }

    @Transactional
    public AppointmentResponseDto checkInAppointment(Long id) {
        Appointment appointment = findAppointment(id);
        appointment.setStatus("CHECKED_IN");
        return toResponseDto(appointmentRepository.save(appointment));
    }

    @Transactional
    public AppointmentResponseDto completeAppointment(Long id) {
        Appointment appointment = findAppointment(id);
        appointment.setStatus("COMPLETED");
        return toResponseDto(appointmentRepository.save(appointment));
    }

    @Transactional
    public AppointmentResponseDto cancelAppointment(Long id) {
        Appointment appointment = findAppointment(id);
        appointment.setStatus("CANCELLED");
        return toResponseDto(appointmentRepository.save(appointment));
    }

    private void mapRequestToEntity(AppointmentRequestDto request, Appointment appointment) {
        appointment.setPatient(findPatient(request.patientId()));
        appointment.setClinician(findUser(request.clinicianId()));
        appointment.setDepartment(request.department().trim());
        appointment.setServiceType(request.serviceType().trim());
        appointment.setStartAt(request.startAt());
        appointment.setEndAt(request.endAt());
        appointment.setCreatedBy(findUser(request.createdById()));
    }

    private void validateTimeRange(LocalDateTime startAt, LocalDateTime endAt) {
        if (!startAt.isBefore(endAt)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Appointment start time must be before end time");
        }
    }

    private void ensureClinicianAvailable(Long clinicianId, LocalDateTime startAt, LocalDateTime endAt, Long currentAppointmentId) {
        boolean overlaps = currentAppointmentId == null
                ? appointmentRepository.existsByClinicianUserIdAndStartAtLessThanAndEndAtGreaterThanAndStatusNotIn(
                        clinicianId,
                        endAt,
                        startAt,
                        NON_BLOCKING_STATUSES
                )
                : appointmentRepository.existsByClinicianUserIdAndStartAtLessThanAndEndAtGreaterThanAndStatusNotInAndApptIdNot(
                        clinicianId,
                        endAt,
                        startAt,
                        NON_BLOCKING_STATUSES,
                        currentAppointmentId
                );

        if (overlaps) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Clinician already has an appointment in this slot");
        }
    }

    private Appointment findAppointment(Long id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Appointment not found with id: " + id));
    }

    private Patient findPatient(Long id) {
        return patientRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found with id: " + id));
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id: " + id));
    }

    private String resolveStatus(String requestedStatus, String fallback) {
        if (requestedStatus == null || requestedStatus.isBlank()) {
            return fallback;
        }
        return requestedStatus.trim().toUpperCase(Locale.ROOT);
    }

    private AppointmentResponseDto toResponseDto(Appointment appointment) {
        return new AppointmentResponseDto(
                appointment.getApptId(),
                appointment.getPatient().getPatientId(),
                appointment.getPatient().getMrn(),
                appointment.getPatient().getName(),
                appointment.getClinician().getUserId(),
                appointment.getClinician().getName(),
                appointment.getDepartment(),
                appointment.getServiceType(),
                appointment.getStartAt(),
                appointment.getEndAt(),
                appointment.getStatus(),
                appointment.getCreatedBy().getUserId(),
                appointment.getCreatedBy().getName(),
                appointment.getCreatedAt()
        );
    }
}
