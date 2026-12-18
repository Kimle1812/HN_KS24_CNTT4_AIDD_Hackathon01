package com.tutorhub.service;

import java.time.LocalTime;

final class SessionExtensionPricing {
  private static final LocalTime EVENING_START = LocalTime.of(18, 0);

  private SessionExtensionPricing() {}

  static long calculateFee(int hourlyRate, LocalTime firstHourStart, int extraHours) {
    long fee = 0;
    for (int hour = 0; hour < extraHours; hour++) {
      LocalTime hourStart = firstHourStart.plusHours(hour);
      fee += hourStart.isBefore(EVENING_START) ? hourlyRate : Math.floorDiv(hourlyRate * 3L, 2);
    }
    return fee;
  }
}
