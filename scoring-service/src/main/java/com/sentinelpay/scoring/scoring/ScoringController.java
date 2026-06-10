package com.sentinelpay.scoring.scoring;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Tag(name = "Scores", description = "Retrieve velocity-based risk scores for transactions")
@RestController
@RequestMapping("/transactions")
@RequiredArgsConstructor
public class ScoringController {

    private final ScoreResultRepository repository;

    @Operation(
            summary = "Get risk score",
            description = "Returns the risk score and decision (ALLOW / REVIEW / BLOCK) for a transaction. " +
                          "Returns 404 if scoring has not completed yet — retry after a moment."
    )
    @ApiResponse(responseCode = "200", description = "Score available")
    @ApiResponse(responseCode = "404", description = "Score not yet computed or transaction ID not found")
    @GetMapping("/{id}/score")
    public ResponseEntity<ScoreResponse> getScore(@PathVariable UUID id) {
        return repository.findById(id)
                .map(ScoreResponse::from)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
