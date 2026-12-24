package com.lawfirm.backend.appointment;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** An appointment as an iCalendar (RFC 5545) document. Re-sending the same uid updates the reader's entry. */
final class CalendarInvite {

    private static final DateTimeFormatter UTC =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private CalendarInvite() {
    }

    static String of(Appointment a) {
        boolean canceled = a.getStatus() == AppointmentStatus.CANCELED;
        String now = UTC.format(Instant.now());
        return String.join("\r\n",
                "BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//Luat Nghiep Hung//Lich hen//VI", "METHOD:PUBLISH",
                "BEGIN:VEVENT",
                "UID:" + a.getId() + "@luat-nghiep-hung",
                "SEQUENCE:" + Instant.now().getEpochSecond() / 60,
                "DTSTAMP:" + now,
                "DTSTART:" + UTC.format(a.getScheduledAt()),
                "DTEND:" + UTC.format(a.endsAt()),
                "SUMMARY:Lịch hẹn với Luật Nghiệp Hưng",
                "LOCATION:" + escape(a.getLocationOrLink()),
                "STATUS:" + (canceled ? "CANCELLED" : "CONFIRMED"),
                "END:VEVENT", "END:VCALENDAR", "");
    }

    private static String escape(String text) {
        return text == null ? "" : text.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;")
                .replaceAll("\\R", "\\\\n");
    }
}
