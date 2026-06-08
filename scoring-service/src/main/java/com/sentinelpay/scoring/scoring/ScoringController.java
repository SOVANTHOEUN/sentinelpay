package com.sentinelpay.scoring.scoring;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/transactions")
@RequiredArgsConstructor
public class ScoringController {

    private final ScoreResultRepository repository;

    @GetMapping("/{id}/score")
    public ResponseEntity<ScoreResponse> getScore(@PathVariable UUID id) {
        return repository.findById(id)
                .map(ScoreResponse::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
