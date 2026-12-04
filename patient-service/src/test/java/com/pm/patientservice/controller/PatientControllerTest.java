package com.pm.patientservice.controller;

import com.pm.patientservice.dto.PatientResponseDTO;
import com.pm.patientservice.exception.EmailAlreadyExistsException;
import com.pm.patientservice.exception.PatientNotFoundException;
import com.pm.patientservice.service.PatientService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PatientController.class)
class PatientControllerTest {

    private static final String WITHOUT_REGISTERED_DATE = """
            {"name":"Zoe Zimmer","email":"zoe@example.com","address":"1 Main Street","dateOfBirth":"1995-09-09"}
            """;
    private static final String COMPLETE = """
            {"name":"Zoe Zimmer","email":"zoe@example.com","address":"1 Main Street","dateOfBirth":"1995-09-09",
             "registeredDate":"2026-01-10"}
            """;

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private PatientService patientService;

    @Test
    void createReportsEachInvalidField() throws Exception {
        mockMvc.perform(post("/patients").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.name").value("Name is required"))
                .andExpect(jsonPath("$.email").value("Email should be valid"));

        verifyNoInteractions(patientService);
    }

    @Test
    void registeredDateIsRequiredOnlyWhenCreating() throws Exception {
        when(patientService.updatePatient(any(), any())).thenReturn(new PatientResponseDTO());

        mockMvc.perform(post("/patients").contentType(MediaType.APPLICATION_JSON).content(WITHOUT_REGISTERED_DATE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.registeredDate").value("Registered date is required"));
        mockMvc.perform(put("/patients/{id}", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .content(WITHOUT_REGISTERED_DATE))
                .andExpect(status().isOk());
    }

    @Test
    void unknownPatientReturnsNotFound() throws Exception {
        UUID id = UUID.randomUUID();
        when(patientService.getPatient(id)).thenThrow(new PatientNotFoundException("unknown"));

        mockMvc.perform(get("/patients/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void brokenPatientRuleReturnsBadRequest() throws Exception {
        when(patientService.createPatient(any())).thenThrow(new IllegalArgumentException("Address too short"));

        mockMvc.perform(post("/patients").contentType(MediaType.APPLICATION_JSON).content(COMPLETE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Address too short"));
    }

    @Test
    void duplicateEmailReturnsConflict() throws Exception {
        when(patientService.createPatient(any())).thenThrow(new EmailAlreadyExistsException("zoe@example.com"));

        mockMvc.perform(post("/patients").contentType(MediaType.APPLICATION_JSON).content(COMPLETE))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email address already exists"));
    }
}
