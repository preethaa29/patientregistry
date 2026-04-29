package com.HospitalManagement.service;

import com.HospitalManagement.entity.Patient;
import com.HospitalManagement.repository.PatientRepository;
import com.HospitalManagement.requestdto.PatientRequestDto;
import com.HospitalManagement.responsedto.PatientResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PatientService {

    private static final String ACTIVE = "ACTIVE";

    private final PatientRepository patientRepository;

    public List<PatientResponseDto> getAllPatients() {
        return patientRepository.findAll()
                .stream()
                .map(this::toResponseDto)
                .toList();
    }

    public PatientResponseDto getPatientById(Long id) {
        return toResponseDto(findPatient(id));
    }

    public PatientResponseDto getPatientByMrn(String mrn) {
        Patient patient = patientRepository.findByMrn(mrn.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found with MRN: " + mrn));
        return toResponseDto(patient);
    }

    @Transactional
    public PatientResponseDto registerPatient(PatientRequestDto request) {
        Patient patient = new Patient();
        patient.setMrn(resolveMrn(request.mrn()));
        patient.setName(request.name().trim());
        patient.setDob(request.dob());
        patient.setGender(request.gender().trim().toUpperCase(Locale.ROOT));
        patient.setContactInfoJson(request.contactInfoJson());
        patient.setAddressJson(request.addressJson());
        patient.setPrimaryContact(request.primaryContact().trim());
        patient.setInsuranceId(blankToNull(request.insuranceId()));
        patient.setStatus(resolveStatus(request.status(), ACTIVE));

        return toResponseDto(patientRepository.save(patient));
    }

    @Transactional
    public PatientResponseDto updatePatient(Long id, PatientRequestDto request) {
        Patient patient = findPatient(id);

        if (request.mrn() != null && !request.mrn().isBlank() && !request.mrn().equalsIgnoreCase(patient.getMrn())) {
            if (patientRepository.existsByMrn(request.mrn().trim().toUpperCase(Locale.ROOT))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "MRN already exists: " + request.mrn());
            }
            patient.setMrn(request.mrn().trim().toUpperCase(Locale.ROOT));
        }

        patient.setName(request.name().trim());
        patient.setDob(request.dob());
        patient.setGender(request.gender().trim().toUpperCase(Locale.ROOT));
        patient.setContactInfoJson(request.contactInfoJson());
        patient.setAddressJson(request.addressJson());
        patient.setPrimaryContact(request.primaryContact().trim());
        patient.setInsuranceId(blankToNull(request.insuranceId()));
        patient.setStatus(resolveStatus(request.status(), patient.getStatus()));

        return toResponseDto(patientRepository.save(patient));
    }

    @Transactional
    public void deactivatePatient(Long id) {
        Patient patient = findPatient(id);
        patient.deactivate();
        patientRepository.save(patient);
    }

    private Patient findPatient(Long id) {
        return patientRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient not found with id: " + id));
    }

    private String resolveMrn(String requestedMrn) {
        if (requestedMrn != null && !requestedMrn.isBlank()) {
            String mrn = requestedMrn.trim().toUpperCase(Locale.ROOT);
            if (patientRepository.existsByMrn(mrn)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "MRN already exists: " + mrn);
            }
            return mrn;
        }

        String mrn;
        do {
            mrn = "MRN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        } while (patientRepository.existsByMrn(mrn));
        return mrn;
    }

    private String resolveStatus(String requestedStatus, String fallback) {
        if (requestedStatus == null || requestedStatus.isBlank()) {
            return fallback;
        }
        return requestedStatus.trim().toUpperCase(Locale.ROOT);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private PatientResponseDto toResponseDto(Patient patient) {
        return new PatientResponseDto(
                patient.getPatientId(),
                patient.getMrn(),
                patient.getName(),
                patient.getDob(),
                patient.getGender(),
                patient.getContactInfoJson(),
                patient.getAddressJson(),
                patient.getPrimaryContact(),
                patient.getInsuranceId(),
                patient.getStatus(),
                patient.getCreatedAt(),
                patient.getUpdatedAt()
        );
    }
}
