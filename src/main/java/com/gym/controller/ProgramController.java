package com.gym.controller;

import com.gym.model.WorkoutProgram;
import com.gym.service.ProgramRecommendationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.SQLException;
import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/programs")
public class ProgramController {

    private final ProgramRecommendationService recommendationService;

    public ProgramController(ProgramRecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping
    public ResponseEntity<List<WorkoutProgram>> listPrograms() throws SQLException {
        return ResponseEntity.ok(recommendationService.getAllPrograms());
    }

    @GetMapping("/{id}")
    public ResponseEntity<WorkoutProgram> getProgram(@PathVariable Long id) throws SQLException {
        WorkoutProgram program = recommendationService.getProgramById(id)
                .orElseThrow(() -> new NoSuchElementException("Program bulunamadı (ID: " + id + ")"));
        return ResponseEntity.ok(program);
    }
}
