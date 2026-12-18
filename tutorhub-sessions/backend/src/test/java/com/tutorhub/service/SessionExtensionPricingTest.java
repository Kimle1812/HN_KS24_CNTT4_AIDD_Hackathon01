package com.tutorhub.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SessionExtensionPricingTest {
  @ParameterizedTest
  @CsvSource({
      "200000, 16:00, 1, 200000",
      "200000, 18:00, 1, 300000",
      "200000, 17:00, 2, 500000",
      "200001, 17:00, 2, 500002",
      "200001, 18:00, 2, 600002",
      "2147483647, 18:00, 2, 6442450940"
  })
  void pricesEachHourAndRoundsDownBeforeAdding(int hourlyRate, String start, int hours, long expected) {
    assertEquals(expected, SessionExtensionPricing.calculateFee(hourlyRate, LocalTime.parse(start), hours));
  }
}
