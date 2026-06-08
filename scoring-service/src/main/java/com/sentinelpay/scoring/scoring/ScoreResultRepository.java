package com.sentinelpay.scoring.scoring;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ScoreResultRepository extends JpaRepository<ScoreResult, UUID> {}
