package com.lawfirm.backend.feedback;

import com.lawfirm.backend.common.exception.ResourceNotFoundException;
import com.lawfirm.backend.common.response.PageResponse;
import com.lawfirm.backend.common.security.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;

@RestController
@RequestMapping("/chat-feedback")
@RequiredArgsConstructor
public class ChatFeedbackController {

    private static final String STAFF = "hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT','LAWYER')";

    public record FeedbackRequest(@NotNull Boolean helpful, @NotBlank @Size(max = 5000) String question,
                                  @NotBlank @Size(max = 30000) String answer, @Size(max = 1000) String comment) {
    }

    public record ReviewRequest(@NotNull Boolean reviewed) {
    }

    public record FeedbackResponse(String id, boolean helpful, String question, String answer, String comment,
                                   boolean reviewed, Instant createdAt) {
        static FeedbackResponse of(ChatFeedback f) {
            return new FeedbackResponse(f.getId(), f.isHelpful(), f.getQuestion(), f.getAnswer(), f.getComment(),
                    f.isReviewed(), f.getCreatedAt());
        }
    }

    private final ChatFeedbackRepository feedback;
    private final RateLimiter rateLimiter;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void submit(@Valid @RequestBody FeedbackRequest request, HttpServletRequest http) {
        rateLimiter.hit("chat-feedback:" + http.getRemoteAddr(), 20, Duration.ofMinutes(10));
        ChatFeedback item = new ChatFeedback();
        item.setHelpful(request.helpful());
        item.setQuestion(request.question());
        item.setAnswer(request.answer());
        item.setComment(request.comment());
        feedback.save(item);
    }

    @GetMapping
    @PreAuthorize(STAFF)
    public PageResponse<FeedbackResponse> list(@RequestParam(required = false) Boolean helpful,
                                               @RequestParam(required = false) Boolean reviewed,
                                               @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(feedback.search(helpful, reviewed, pageable), FeedbackResponse::of);
    }

    @PatchMapping("/{id}")
    @PreAuthorize(STAFF)
    @Transactional
    public FeedbackResponse review(@PathVariable String id, @Valid @RequestBody ReviewRequest request) {
        ChatFeedback item = feedback.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phản hồi"));
        item.setReviewed(request.reviewed());
        return FeedbackResponse.of(item);
    }
}
