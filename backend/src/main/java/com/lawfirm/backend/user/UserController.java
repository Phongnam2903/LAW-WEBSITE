package com.lawfirm.backend.user;

import com.lawfirm.backend.common.response.PageResponse;
import com.lawfirm.backend.user.UserDtos.CreateUserRequest;
import com.lawfirm.backend.user.UserDtos.UpdateUserRequest;
import com.lawfirm.backend.user.UserDtos.UserResponse;
import com.lawfirm.backend.user.UserDtos.UserSummary;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService service;
    private final UserRepository users;

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public PageResponse<UserResponse> list(@RequestParam(required = false) RoleName role,
                                           @RequestParam(required = false) String q,
                                           @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return PageResponse.of(users.search(role, StringUtils.hasText(q) ? q.trim() : null, pageable), UserResponse::of);
    }

    /** Staff who can be handed a lead or case. */
    @GetMapping("/assignable")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','LEGAL_ASSISTANT','CONTENT_CREATOR')")
    public List<UserSummary> assignable() {
        return users.findByRoleInAndActiveTrueOrderByFullName(List.of(RoleName.LAWYER, RoleName.LEGAL_ASSISTANT))
                .stream().map(UserSummary::of).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public UserResponse get(@PathVariable String id) {
        return UserResponse.of(service.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public UserResponse create(@Valid @RequestBody CreateUserRequest request) {
        return UserResponse.of(service.create(request));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public UserResponse update(@PathVariable String id, @Valid @RequestBody UpdateUserRequest request) {
        return UserResponse.of(service.update(id, request));
    }
}
