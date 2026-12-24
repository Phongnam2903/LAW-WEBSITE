package com.lawfirm.backend.task;

import com.lawfirm.backend.user.UserDtos.UserSummary;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class TaskDtos {

    private TaskDtos() {
    }

    /** Without an assignee, the task goes to whoever creates it. */
    public record CreateTaskRequest(@NotNull CaseTask.Kind kind, @NotBlank @Size(max = 255) String title,
                                    @NotNull Instant dueAt, String assignedTo, Boolean clientVisible) {
    }

    /** Absent fields stay unchanged. */
    public record UpdateTaskRequest(CaseTask.Kind kind, @Size(min = 1, max = 255) String title, Instant dueAt,
                                    String assignedTo, Boolean clientVisible, Boolean completed) {
    }

    public record TaskResponse(String id, String caseId, String caseTitle, CaseTask.Kind kind, String title,
                               Instant dueAt, UserSummary assignedTo, boolean clientVisible, Instant completedAt) {
        static TaskResponse of(CaseTask t) {
            return new TaskResponse(t.getId(), t.getLegalCase().getId(), t.getLegalCase().getTitle(), t.getKind(),
                    t.getTitle(), t.getDueAt(), UserSummary.of(t.getAssignedTo()), t.isClientVisible(), t.getCompletedAt());
        }
    }
}
