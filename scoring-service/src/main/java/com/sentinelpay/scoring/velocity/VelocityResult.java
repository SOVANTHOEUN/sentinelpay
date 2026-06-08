package com.sentinelpay.scoring.velocity;

import java.util.List;

public record VelocityResult(double score, List<FiredRule> firedRules) {}
