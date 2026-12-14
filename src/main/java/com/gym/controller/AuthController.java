package com.gym.controller;

import com.gym.model.Member;
import com.gym.model.dto.MemberRequest;
import com.gym.model.dto.SessionUser;
import com.gym.service.AuthService;
import com.gym.service.LoginLogService;
import com.gym.service.MemberService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final MemberService memberService;
    private final LoginLogService loginLogService;

    public AuthController(AuthService authService,
                          MemberService memberService,
                          LoginLogService loginLogService) {
        this.authService = authService;
        this.memberService = memberService;
        this.loginLogService = loginLogService;
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(HttpSession session) {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("authenticated", user != null);
        resp.put("user", user);
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, String> body,
                                                     HttpSession session) throws SQLException {
        String role = body.get("role");
        String identifier = body.get("identifier");
        String password = body.get("password");

        SessionUser user = authService.authenticate(role, identifier, password);
        session.setAttribute(AuthService.SESSION_USER_KEY, user);
        loginLogService.recordLoginIfTracked(user.getId(), user.getFullName(), user.getRole());

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("authenticated", true);
        resp.put("user", user);
        resp.put("message", "Hoş geldiniz, " + user.getFullName() + "!");
        return ResponseEntity.ok(resp);
    }

    /**
     * Yeni kullanıcının kendi kendine üye kaydı oluşturup anında Üye Portalı'na giriş yapması.
     */
    @PostMapping("/register-member")
    public ResponseEntity<Map<String, Object>> registerMember(@RequestBody MemberRequest request,
                                                              HttpSession session) throws SQLException {
        if (request.getPassword() == null || request.getPassword().length() < 4) {
            throw new IllegalArgumentException("Kayıt için en az 4 karakterli bir şifre belirleyin.");
        }
        Map<String, Object> created = memberService.createMember(request, true);
        Member member = (Member) created.get("member");

        SessionUser user = new SessionUser(
                "MEMBER",
                member.getId(),
                member.getPhone(),
                member.getFullName(),
                member.getGender(),
                member.getPhotoData()
        );
        session.setAttribute(AuthService.SESSION_USER_KEY, user);
        loginLogService.recordLoginIfTracked(member.getId(), member.getFullName(), "MEMBER");

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("authenticated", true);
        resp.put("user", user);
        resp.put("member", member);
        resp.put("assignmentMessage", created.get("assignmentMessage"));
        resp.put("fallbackUsed", created.get("fallbackUsed"));
        return ResponseEntity.status(HttpStatus.CREATED).body(resp);
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpSession session) {
        session.invalidate();
        return ResponseEntity.ok(Map.of("authenticated", false, "message", "Oturum kapatıldı."));
    }

    @PostMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(@RequestBody Map<String, String> body,
                                                              HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        if (user == null) {
            throw new IllegalArgumentException("Şifre değiştirmek için oturum açmalısınız.");
        }
        authService.changePassword(user, body.get("currentPassword"), body.get("newPassword"));
        return ResponseEntity.ok(Map.of("message", "Şifreniz başarıyla güncellendi."));
    }
}
