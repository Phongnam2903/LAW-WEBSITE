package com.lawfirm.backend.task;

import com.lawfirm.backend.common.util.OfficeTime;
import com.lawfirm.backend.notification.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Missing a procedural deadline can lose a case, so each task is announced three times: 3 days before,
 * 1 day before and once overdue.
 */
@Component
@RequiredArgsConstructor
public class TaskReminder {

    private static final Duration FIRST = Duration.ofDays(3);
    private static final Duration SECOND = Duration.ofDays(1);

    private final CaseTaskRepository tasks;
    private final NotificationService notifications;

    @Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
    @Transactional
    public void remind() {
        Instant now = Instant.now();
        for (CaseTask task : tasks.findNeedingReminder(now.plus(FIRST))) {
            int stage = stageAt(task.getDueAt(), now);
            if (tasks.claimReminder(task.getId(), stage) == 1) {
                notifications.notify(List.of(task.getAssignedTo()), "TASK_REMINDER",
                        (stage == 3 ? "QUÁ HẠN: " : "Sắp đến hạn: ") + task.getTitle() + " ("
                                + OfficeTime.format(task.getDueAt()) + ")",
                        "/admin/cases/" + task.getLegalCase().getId());
            }
        }
    }

    static int stageAt(Instant dueAt, Instant now) {
        return !dueAt.isAfter(now) ? 3 : !dueAt.isAfter(now.plus(SECOND)) ? 2 : !dueAt.isAfter(now.plus(FIRST)) ? 1 : 0;
    }
}
