package com.tutorhub.dto;

public record SessionCompletionPreview(
    int actualHours, long adjustedTotal, long studentPoints, long maxPoints, long pointValue, long rewardThreshold) {}
