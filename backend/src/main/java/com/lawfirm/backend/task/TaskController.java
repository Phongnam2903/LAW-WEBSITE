package com.lawfirm.backend.task;

import com.lawfirm.backend.audit.AuditService;
import com.lawfirm.backend.cases.CaseAccess;
import com.lawfirm.backend.cases.CaseStatus;
import com.lawfirm.backend.cases.LegalCase;
import com.lawfirm.backend.common.exception.BusinessRuleException;
import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.common.response.PageResponse;
import com.lawfirm.backend.common.security.CurrentUser;
import com.lawfirm.backend.common.util.OfficeTime;
import com.lawfirm.backend.lead.LeadAccess;
import com.lawfirm.backend.notification.NotificationService;
import com.lawfirm.backend.task.TaskDtos.CreateTaskRequest;
import com.lawfirm.backend.task.TaskDtos.TaskResponse;
import com.lawfirm.backend.task.TaskDtos.UpdateTaskRequest;
import com.lawfirm.backend.user.RoleName;
import com.lawfirm.backend.user.User;
import com.lawfirm.backend.user.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@Transactional
@PreAuthorize("hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT','LAWYER')")
public class TaskController {

    private final CaseTaskRepository tasks;
    private final CaseAccess access;
    private final UserService users;
    private final NotificationService notifications;
    private final AuditService audit;

    @GetMapping("/tasks")
    public PageResponse<TaskResponse> list(@RequestParam(required = false) String caseId,
                                           @RequestParam(defaultValue = "false") boolean mine,
                                           @RequestParam(required = false) Boolean open,
                                           @RequestParam(required = false) Instant from,
                                           @RequestParam(required = false) Instant to,
                                           @PageableDefault(sort = "dueAt") Pageable pageable) {
        CurrentUser user = CurrentUser.require();
        return PageResponse.of(tasks.search(LeadAccess.scopeOf(user), caseId, mine ? user.id() : null, open, from, to,
                pageable), TaskResponse::of);
    }

    @PostMapping("/cases/{caseId}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@PathVariable String caseId, @Valid @RequestBody CreateTaskRequest request) {
        CaseTask task = new CaseTask();
        task.setLegalCase(openCase(caseId));
        task.setKind(request.kind());
        task.setTitle(request.title().trim());
        setDueAt(task, request.dueAt());
        assign(task, StringUtils.hasText(request.assignedTo()) ? request.assignedTo() : CurrentUser.require().id());
        task.setClientVisible(Boolean.TRUE.equals(request.clientVisible()));
        tasks.save(task);
        audit.record("CREATE", "TASK", task.getId(), null, snapshot(task));
        return TaskResponse.of(task);
    }

    @PatchMapping("/tasks/{id}")
    public TaskResponse update(@PathVariable String id, @Valid @RequestBody UpdateTaskRequest request) {
        CaseTask task = get(id);
        Map<String, Object> before = snapshot(task);
        if (request.kind() != null) {
            task.setKind(request.kind());
        }
        if (request.title() != null) {
            task.setTitle(request.title().trim());
        }
        if (request.dueAt() != null && !request.dueAt().equals(task.getDueAt())) {
            setDueAt(task, request.dueAt());
        }
        if (request.assignedTo() != null && !request.assignedTo().equals(task.getAssignedTo().getId())) {
            assign(task, request.assignedTo());
        }
        if (request.clientVisible() != null) {
            task.setClientVisible(request.clientVisible());
        }
        if (request.completed() != null) {
            task.setCompletedAt(!request.completed() ? null
                    : task.getCompletedAt() != null ? task.getCompletedAt() : Instant.now());
        }
        Map<String, Object> after = snapshot(task);
        if (!before.equals(after)) {
            audit.record("UPDATE", "TASK", id, before, after);
        }
        return TaskResponse.of(task);
    }

    @DeleteMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        CaseTask task = get(id);
        audit.record("DELETE", "TASK", id, snapshot(task), null);
        tasks.delete(task);
    }

    /** Whoever may open the case may work on its tasks. */
    private CaseTask get(String id) {
        CaseTask task = tasks.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy việc cần làm"));
        openCase(task.getLegalCase().getId());
        return task;
    }

    private LegalCase openCase(String id) {
        LegalCase legalCase = access.get(id);
        if (legalCase.getStatus() == CaseStatus.CLOSED) {
            throw BusinessRuleException.conflict("Hồ sơ đã đóng");
        }
        return legalCase;
    }

    /** A new due time starts the reminders over, skipping those whose moment has already passed. */
    private static void setDueAt(CaseTask task, Instant dueAt) {
        task.setDueAt(dueAt);
        task.setReminderStage(TaskReminder.stageAt(dueAt, Instant.now()));
    }

    private void assign(CaseTask task, String userId) {
        User assignee = users.getAssignable(userId,
                List.of(RoleName.SUPER_ADMIN, RoleName.LEGAL_ASSISTANT, RoleName.LAWYER));
        // Anyone else could not open the case the task is about.
        if (assignee.getRole() == RoleName.LAWYER
                && task.getLegalCase().getLawyers().stream().noneMatch(l -> l.getId().equals(userId))) {
            throw BusinessRuleException.badRequest("Luật sư này chưa được phân công vào hồ sơ");
        }
        task.setAssignedTo(assignee);
        if (!userId.equals(CurrentUser.require().id())) {
            notifications.notify(List.of(assignee), "TASK_ASSIGNED", "Bạn được giao việc: " + task.getTitle()
                    + " (hạn " + OfficeTime.format(task.getDueAt()) + ")", "/admin/cases/" + task.getLegalCase().getId());
        }
    }

    private static Map<String, Object> snapshot(CaseTask t) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("title", t.getTitle());
        values.put("kind", t.getKind());
        values.put("dueAt", t.getDueAt());
        values.put("assignedTo", t.getAssignedTo().getId());
        values.put("clientVisible", t.isClientVisible());
        values.put("completed", t.getCompletedAt() != null);
        return values;
    }
}
