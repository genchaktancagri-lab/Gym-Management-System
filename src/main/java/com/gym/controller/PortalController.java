package com.gym.controller;

import com.gym.model.Member;
import com.gym.model.Trainer;
import com.gym.model.WorkoutProgram;
import com.gym.model.dto.CustomProgramRequest;
import com.gym.model.dto.MemberProgramDetail;
import com.gym.model.dto.PackageChangeRequest;
import com.gym.model.dto.SessionUser;
import com.gym.service.AuthService;
import com.gym.service.MemberService;
import com.gym.service.ProgramRecommendationService;
import com.gym.service.TrainerService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Antrenörlere özel (/api/portal/trainer/**) ve Üyelere özel (/api/portal/member/**)
 * rol korumalı portal API uç noktaları.
 */
@RestController
@RequestMapping("/api/portal")
public class PortalController {

    private final TrainerService trainerService;
    private final MemberService memberService;
    private final ProgramRecommendationService programRecommendationService;

    public PortalController(TrainerService trainerService,
                            MemberService memberService,
                            ProgramRecommendationService programRecommendationService) {
        this.trainerService = trainerService;
        this.memberService = memberService;
        this.programRecommendationService = programRecommendationService;
    }

    // ==================== ANTRENÖR PORTALI ====================

    @GetMapping("/trainer/dashboard")
    public ResponseEntity<Map<String, Object>> trainerDashboard(HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        Trainer trainer = trainerService.getTrainerById(user.getId());
        List<Member> myMembers = memberService.getMembersByTrainerId(trainer.getId());

        int femaleCount = (int) myMembers.stream().filter(m -> "KADIN".equalsIgnoreCase(m.getGender())).count();
        int maleCount = (int) myMembers.stream().filter(m -> "ERKEK".equalsIgnoreCase(m.getGender())).count();
        int expiringCount = (int) myMembers.stream().filter(m -> m.isExpiringSoon() || m.isExpired()).count();

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("trainer", trainer);
        resp.put("members", myMembers);
        resp.put("femaleCount", femaleCount);
        resp.put("maleCount", maleCount);
        resp.put("expiringCount", expiringCount);
        return ResponseEntity.ok(resp);
    }

    @GetMapping("/trainer/members/{memberId}/program")
    public ResponseEntity<MemberProgramDetail> trainerMemberProgram(@PathVariable Long memberId,
                                                                    HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        Member member = memberService.getMemberById(memberId);
        if (member.getTrainerId() == null || !member.getTrainerId().equals(user.getId())) {
            throw new IllegalArgumentException("Yalnızca kendi sporcularınızın programlarını görüntüleyebilirsiniz.");
        }
        return ResponseEntity.ok(programRecommendationService.buildPersonalizedDetail(member));
    }

    @PutMapping("/trainer/members/{memberId}/program")
    public ResponseEntity<Map<String, Object>> saveMemberCustomProgram(@PathVariable Long memberId,
                                                                       @RequestBody CustomProgramRequest request,
                                                                       HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        return ResponseEntity.ok(programRecommendationService.saveMemberCustomProgram(user.getId(), memberId, request));
    }

    @DeleteMapping("/trainer/members/{memberId}/program")
    public ResponseEntity<Map<String, Object>> resetMemberCustomProgram(@PathVariable Long memberId,
                                                                        HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        return ResponseEntity.ok(programRecommendationService.resetMemberCustomProgram(user.getId(), memberId));
    }

    @GetMapping("/trainer/programs")
    public ResponseEntity<List<WorkoutProgram>> listTrainerPrograms(HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        return ResponseEntity.ok(programRecommendationService.getTrainerPrograms(user.getId()));
    }

    @PostMapping("/trainer/programs")
    public ResponseEntity<WorkoutProgram> createTrainerProgram(@RequestBody CustomProgramRequest request,
                                                               HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        return ResponseEntity.ok(programRecommendationService.createTrainerProgram(user.getId(), request));
    }

    @PutMapping("/trainer/programs/{programId}")
    public ResponseEntity<WorkoutProgram> updateTrainerProgram(@PathVariable Long programId,
                                                               @RequestBody CustomProgramRequest request,
                                                               HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        return ResponseEntity.ok(programRecommendationService.updateTrainerProgram(user.getId(), programId, request));
    }

    @DeleteMapping("/trainer/programs/{programId}")
    public ResponseEntity<Map<String, String>> deleteTrainerProgram(@PathVariable Long programId,
                                                                    HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        programRecommendationService.deleteTrainerProgram(user.getId(), programId);
        return ResponseEntity.ok(Map.of("message", "Özel program şablonu silindi."));
    }

    @PutMapping("/trainer/members/{memberId}/measurements")
    public ResponseEntity<Map<String, Object>> updateMemberMeasurements(@PathVariable Long memberId,
                                                                        @RequestBody Map<String, Object> body,
                                                                        HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        Double heightCm = body.get("heightCm") != null ? Double.valueOf(body.get("heightCm").toString()) : null;
        Double weightKg = body.get("weightKg") != null ? Double.valueOf(body.get("weightKg").toString()) : null;
        String trainerNote = body.get("trainerNote") != null ? body.get("trainerNote").toString() : null;

        Member updated = memberService.updateMeasurementsByTrainer(user.getId(), memberId, heightCm, weightKg, trainerNote);
        return ResponseEntity.ok(Map.of(
                "member", updated,
                "message", "Üye ölçümleri, VKİ programı ve antrenör notu güncellendi."
        ));
    }

    @PutMapping("/trainer/profile")
    public ResponseEntity<Map<String, Object>> updateTrainerProfile(@RequestBody Map<String, String> body,
                                                                    HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        Trainer updated = trainerService.updateOwnProfile(
                user.getId(),
                body.get("phone"),
                body.get("specialty"),
                body.get("photoData")
        );

        user.setUsernameOrPhone(updated.getPhone());
        user.setPhotoData(updated.getPhotoData());
        session.setAttribute(AuthService.SESSION_USER_KEY, user);

        return ResponseEntity.ok(Map.of(
                "trainer", updated,
                "user", user,
                "message", "Antrenör profiliniz başarıyla güncellendi."
        ));
    }

    // ==================== ÜYE PORTALI ====================

    @GetMapping("/member/overview")
    public ResponseEntity<Map<String, Object>> memberOverview(HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        Member member = memberService.getMemberById(user.getId());
        MemberProgramDetail programDetail = programRecommendationService.buildPersonalizedDetail(member);

        Trainer assignedTrainer = null;
        if (member.getTrainerId() != null) {
            try {
                assignedTrainer = trainerService.getTrainerById(member.getTrainerId());
            } catch (Exception ignored) {
                // Antrenör silinmişse null döner
            }
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("member", member);
        resp.put("assignedTrainer", assignedTrainer);
        resp.put("programDetail", programDetail);
        return ResponseEntity.ok(resp);
    }

    @PutMapping("/member/profile")
    public ResponseEntity<Map<String, Object>> updateMemberProfile(@RequestBody Map<String, Object> body,
                                                                   HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        String phone = body.get("phone") != null ? body.get("phone").toString() : null;
        Double heightCm = body.get("heightCm") != null ? Double.valueOf(body.get("heightCm").toString()) : null;
        Double weightKg = body.get("weightKg") != null ? Double.valueOf(body.get("weightKg").toString()) : null;
        String photoData = body.get("photoData") != null ? body.get("photoData").toString() : null;

        Member updated = memberService.updateOwnProfile(user.getId(), phone, heightCm, weightKg, photoData);

        user.setUsernameOrPhone(updated.getPhone());
        user.setPhotoData(updated.getPhotoData());
        session.setAttribute(AuthService.SESSION_USER_KEY, user);

        return ResponseEntity.ok(Map.of(
                "member", updated,
                "user", user,
                "message", "Profiliniz ve VKİ tabanlı programınız güncellendi."
        ));
    }

    @PostMapping("/member/change-package")
    public ResponseEntity<Map<String, Object>> changeMemberPackage(@RequestBody PackageChangeRequest request,
                                                                   HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        Map<String, Object> result = memberService.changeMemberPackage(user.getId(), request);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/member/trainers")
    public ResponseEntity<List<Trainer>> listAvailableTrainersForMember() throws SQLException {
        return ResponseEntity.ok(trainerService.getAllTrainers());
    }

    @PutMapping("/member/trainer")
    public ResponseEntity<Map<String, Object>> changeMemberTrainer(@RequestBody Map<String, Object> body,
                                                                   HttpSession session) throws SQLException {
        SessionUser user = (SessionUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        Long trainerId = body.get("trainerId") != null ? Long.valueOf(body.get("trainerId").toString()) : null;
        return ResponseEntity.ok(memberService.changeOwnTrainer(user.getId(), trainerId));
    }
}
