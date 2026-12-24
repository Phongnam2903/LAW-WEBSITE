package com.lawfirm.backend.dashboard;

import com.lawfirm.backend.appointment.AppointmentDtos.AppointmentResponse;
import com.lawfirm.backend.appointment.AppointmentRepository;
import com.lawfirm.backend.cases.CaseRepository;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.lead.LeadAccess;
import com.lawfirm.backend.lead.LeadRepository;
import com.lawfirm.backend.user.RoleName;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Figures cover only the records the caller may open. Content creators get none of them. */
@RestController
@RequiredArgsConstructor
public class DashboardController {

    private static final ZoneId OFFICE_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int DAYS = 14;

    private final LeadRepository leads;
    private final CaseRepository cases;
    private final AppointmentRepository appointments;

    public record Dashboard(Map<String, Long> leadsByStatus, Map<String, Long> leadsBySource,
                            Map<String, Long> casesByStatus, Map<String, Long> appointmentsByStatus,
                            Map<LocalDate, Long> leadsPerDay, List<AppointmentResponse> upcomingAppointments) {
    }

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    public Dashboard dashboard() {
        CurrentUser user = CurrentUser.require();
        if (user.is(RoleName.CONTENT_CREATOR)) {
            return new Dashboard(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), List.of());
        }
        String scope = LeadAccess.scopeOf(user);
        return new Dashboard(toMap(leads.countByStatus(scope)), toMap(leads.countBySource(scope)),
                toMap(cases.countByStatus(scope)), toMap(appointments.countByStatus(scope)), leadsPerDay(scope),
                appointments.search(scope, null, null, null, Instant.now(), null,
                                PageRequest.of(0, 8, Sort.by("scheduledAt")))
                        .stream().filter(a -> !a.getStatus().targets().isEmpty()).map(AppointmentResponse::of).toList());
    }

    private Map<LocalDate, Long> leadsPerDay(String scope) {
        LocalDate today = LocalDate.now(OFFICE_ZONE);
        Map<LocalDate, Long> days = new LinkedHashMap<>();
        for (int i = DAYS - 1; i >= 0; i--) {
            days.put(today.minusDays(i), 0L);
        }
        Instant since = today.minusDays(DAYS - 1).atStartOfDay(OFFICE_ZONE).toInstant();
        leads.findCreationTimesSince(scope, since)
                .forEach(t -> days.merge(LocalDate.ofInstant(t, OFFICE_ZONE), 1L, Long::sum));
        return days;
    }

    private static Map<String, Long> toMap(List<Object[]> rows) {
        Map<String, Long> counts = new LinkedHashMap<>();
        rows.forEach(row -> counts.put(row[0].toString(), (Long) row[1]));
        return counts;
    }
}
