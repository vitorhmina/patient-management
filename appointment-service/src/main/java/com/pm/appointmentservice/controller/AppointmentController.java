package com.pm.appointmentservice.controller;

import com.pm.appointmentservice.dto.AppointmentResponseDTO;
import com.pm.appointmentservice.service.AppointmentService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/appointments")
@Tag(name = "Appointment", description = "API for managing patients")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService){
        this.appointmentService=appointmentService;
    }

    @GetMapping
    public List<AppointmentResponseDTO> getAppointmentByDataRange(
            @RequestParam LocalDateTime from,
            @RequestParam LocalDateTime to
    ){
        return appointmentService.getAppointmentByDateRange(from, to);
    }
}
