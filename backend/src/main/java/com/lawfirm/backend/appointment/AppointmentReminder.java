package com.lawfirm.backend.appointment;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/** Reminds the client and the staff in charge once, a day before a confirmed appointment. */
@Component
@RequiredArgsConstructor
public class AppointmentReminder {

    static final Duration LEAD_TIME = Duration.ofHours(24);

    private final AppointmentRepository appointments;
    private final AppointmentService service;

    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    @Transactional
    public void remindUpcoming() {
        Instant now = Instant.now();
        for (Appointment appointment : appointments.findUnreminded(now, now.plus(LEAD_TIME))) {
            // The update decides which instance sends the reminder when several run at once.
            if (appointments.claimReminder(appointment.getId(), now) == 1) {
                service.remind(appointment);
            }
        }
    }
}
