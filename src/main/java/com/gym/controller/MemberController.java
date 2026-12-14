package com.gym.controller;

import com.gym.model.Member;
import com.gym.model.dto.MemberProgramDetail;
import com.gym.model.dto.MemberRequest;
import com.gym.service.MemberService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/members")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    public ResponseEntity<List<Member>> listMembers(
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) String search) throws SQLException {
        return ResponseEntity.ok(memberService.getMembers(gender, search));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Member> getMember(@PathVariable Long id) throws SQLException {
        return ResponseEntity.ok(memberService.getMemberById(id));
    }

    @GetMapping("/{id}/program")
    public ResponseEntity<MemberProgramDetail> getMemberProgram(@PathVariable Long id) throws SQLException {
        return ResponseEntity.ok(memberService.getMemberProgram(id));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createMember(@RequestBody MemberRequest request) throws SQLException {
        Map<String, Object> result = memberService.createMember(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateMember(@PathVariable Long id,
                                                            @RequestBody MemberRequest request) throws SQLException {
        return ResponseEntity.ok(memberService.updateMember(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteMember(@PathVariable Long id) throws SQLException {
        memberService.deleteMember(id);
        return ResponseEntity.ok(Map.of("message", "Üye kaydı başarıyla silindi."));
    }
}
