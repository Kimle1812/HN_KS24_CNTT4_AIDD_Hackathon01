package com.tutorhub.dto;

import java.math.BigDecimal;

public record SessionReportResponse(long completedCount, long cancelledCount, int cancellationRate, BigDecimal revenue) {}
