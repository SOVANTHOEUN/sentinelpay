package com.sentinelpay.scoring.scoring;

public enum Decision {
    ALLOW, REVIEW, BLOCK;

    public static Decision fromScore(double score) {
        if (score < 0.4) return ALLOW;
        if (score < 0.7) return REVIEW;
        return BLOCK;
    }
}
