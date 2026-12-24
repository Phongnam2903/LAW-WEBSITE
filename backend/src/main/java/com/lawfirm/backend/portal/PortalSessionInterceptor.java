package com.lawfirm.backend.portal;

import com.lawfirm.backend.common.exception.BusinessRuleException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.util.WebUtils;

/**
 * Guards every {@code /portal} route except its sign-in. Handlers take the client's address from the
 * request attribute set here, so a route this interceptor missed would answer an error, not data.
 */
@Component
@RequiredArgsConstructor
public class PortalSessionInterceptor implements HandlerInterceptor {

    static final String COOKIE = "portal_session";
    static final String EMAIL = "portalEmail";

    private final PortalAuthService auth;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Cookie cookie = WebUtils.getCookie(request, COOKIE);
        String email = cookie == null ? null : auth.emailOf(cookie.getValue()).orElse(null);
        if (email == null) {
            throw BusinessRuleException.unauthorized("Bạn cần đăng nhập cổng khách hàng");
        }
        request.setAttribute(EMAIL, email);
        return true;
    }

    @Configuration
    @RequiredArgsConstructor
    static class Registration implements WebMvcConfigurer {

        private final PortalSessionInterceptor interceptor;

        @Override
        public void addInterceptors(InterceptorRegistry registry) {
            registry.addInterceptor(interceptor).addPathPatterns("/portal/**").excludePathPatterns("/portal/auth/**");
        }
    }
}
