package com.lawfirm.backend.report;

import com.lawfirm.backend.audit.AuditService;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.util.OfficeTime;
import com.lawfirm.backend.invoice.InvoiceRepository;
import com.lawfirm.backend.lead.Lead;
import com.lawfirm.backend.lead.LeadStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Figures of a period for the office. Both days count in full, in Vietnam time. */
@RestController
@RequestMapping("/reports")
@RequiredArgsConstructor
@Transactional(readOnly = true)
@PreAuthorize("hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT')")
public class ReportController {

    private static final int MAX_DAYS = 731;
    /** Longer periods are shown by month. */
    private static final int MAX_DAILY = 62;
    private static final int MAX_EXPORT = 20_000;

    private final ReportRepository reports;
    private final InvoiceRepository invoices;
    private final AuditService audit;

    public record LawyerWorkload(String name, long openCases, long closedCases, long assignedLeads) {
    }

    /** {@code leadsOverTime} is keyed by day (2026-12-25) or, for long periods, by month (2026-12). */
    public record Report(long leads, long convertedLeads, Map<String, Long> leadsByStatus, Map<String, Long> leadsBySource,
                         Map<String, Long> leadsByPracticeArea, Map<String, Long> leadsOverTime, long casesOpened,
                         long casesClosed, long paidAmount, long outstandingAmount, List<LawyerWorkload> lawyers) {
    }

    @GetMapping("/summary")
    public Report summary(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        requireValid(from, to);
        Instant start = OfficeTime.startOf(from);
        Instant end = OfficeTime.startOf(to.plusDays(1));
        List<Lead> leads = reports.findLeads(start, end, Limit.unlimited());
        return new Report(leads.size(), leads.stream().filter(l -> l.getStatus() == LeadStatus.CONVERTED).count(),
                count(leads, l -> l.getStatus().name()), count(leads, l -> l.getSource().name()),
                count(leads, l -> l.getPracticeArea() == null ? "other" : l.getPracticeArea()),
                overTime(leads, from, to), reports.countOpened(start, end), reports.countClosed(start, end),
                invoices.sumPaid(start, end), invoices.sumOutstanding(),
                reports.findLawyers().stream().map(u -> new LawyerWorkload(u.getFullName(), reports.countOpenOf(u.getId()),
                        reports.countClosedOf(u.getId(), start, end),
                        leads.stream().filter(l -> l.getAssignedTo() != null && l.getAssignedTo().getId().equals(u.getId())).count()))
                        .toList());
    }

    /** Opens in Excel: the byte order mark is what makes it read the file as UTF-8. */
    @GetMapping("/leads.csv")
    @Transactional
    public ResponseEntity<byte[]> exportLeads(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        requireValid(from, to);
        StringBuilder csv = new StringBuilder("\uFEFF");
        row(csv, "Mã yêu cầu", "Ngày gửi", "Họ tên", "Điện thoại", "Email", "Lĩnh vực", "Nguồn", "Mức độ", "Trạng thái",
                "Phụ trách", "Lý do không tiếp tục");
        for (Lead l : reports.findLeads(OfficeTime.startOf(from), OfficeTime.startOf(to.plusDays(1)), Limit.of(MAX_EXPORT))) {
            row(csv, l.getReferenceCode(), OfficeTime.format(l.getCreatedAt()), l.getFullName(), l.getPhone(), l.getEmail(),
                    l.getPracticeArea(), l.getSource().name(), l.getUrgency().name(), l.getStatus().name(),
                    l.getAssignedTo() == null ? null : l.getAssignedTo().getFullName(), l.getLostReason());
        }
        audit.record("EXPORT", "LEAD", from + "_" + to, null, null);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"yeu-cau-tu-van_" + from + "_" + to + ".csv\"")
                .cacheControl(CacheControl.noStore())
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void requireValid(LocalDate from, LocalDate to) {
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > MAX_DAYS) {
            throw BusinessRuleException.badRequest("Khoảng thời gian không hợp lệ (tối đa 2 năm)");
        }
    }

    private static Map<String, Long> count(List<Lead> leads, Function<Lead, String> key) {
        return leads.stream().collect(Collectors.groupingBy(key, TreeMap::new, Collectors.counting()));
    }

    private static Map<String, Long> overTime(List<Lead> leads, LocalDate from, LocalDate to) {
        boolean daily = ChronoUnit.DAYS.between(from, to) < MAX_DAILY;
        Map<String, Long> counts = new LinkedHashMap<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            counts.putIfAbsent(daily ? day.toString() : YearMonth.from(day).toString(), 0L);
        }
        for (Lead lead : leads) {
            LocalDate day = OfficeTime.dayOf(lead.getCreatedAt());
            counts.merge(daily ? day.toString() : YearMonth.from(day).toString(), 1L, Long::sum);
        }
        return counts;
    }

    private static void row(StringBuilder csv, String... cells) {
        csv.append(Stream.of(cells).map(ReportController::cell).collect(Collectors.joining(","))).append("\r\n");
    }

    /** Guests write some of these values, and a spreadsheet would run one that starts like a formula. */
    private static String cell(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return '"' + text.replace("\"", "\"\"") + '"';
    }
}
