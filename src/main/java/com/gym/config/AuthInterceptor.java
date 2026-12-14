package com.gym.config;

import com.gym.model.dto.SessionUser;
import com.gym.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * Rol bazlı API erişim koruması:
 * - /api/dashboard, /api/members/**, /api/trainers/** -> sadece ADMIN
 * - /api/portal/trainer/** -> sadece TRAINER
 * - /api/portal/member/** -> sadece MEMBER
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String path = request.getRequestURI();

        boolean requiresAdmin = path.startsWith("/api/dashboard")
                || path.startsWith("/api/members")
                || path.startsWith("/api/trainers")
                || path.startsWith("/api/payments")
                || path.startsWith("/api/login-logs");
        boolean requiresTrainer = path.startsWith("/api/portal/trainer");
        boolean requiresMember = path.startsWith("/api/portal/member");

        if (!requiresAdmin && !requiresTrainer && !requiresMember) {
            return true;
        }

        HttpSession session = request.getSession(false);
        SessionUser user = session != null
                ? (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY)
                : null;

        if (user == null) {
            writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED, "Bu işlem için oturum açmanız gerekiyor.");
            return false;
        }

        if (requiresAdmin && !"ADMIN".equals(user.getRole())) {
            writeJsonError(response, HttpServletResponse.SC_FORBIDDEN, "Bu alana yalnızca Yöneticiler erişebilir.");
            return false;
        }
        if (requiresTrainer && !"TRAINER".equals(user.getRole())) {
            writeJsonError(response, HttpServletResponse.SC_FORBIDDEN, "Bu alana yalnızca Antrenörler erişebilir.");
            return false;
        }
        if (requiresMember && !"MEMBER".equals(user.getRole())) {
            writeJsonError(response, HttpServletResponse.SC_FORBIDDEN, "Bu alana yalnızca Üyeler erişebilir.");
            return false;
        }

        return true;
    }

    private void writeJsonError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"" + message.replace("\"", "\\\"") + "\",\"authError\":true}");
    }
}
