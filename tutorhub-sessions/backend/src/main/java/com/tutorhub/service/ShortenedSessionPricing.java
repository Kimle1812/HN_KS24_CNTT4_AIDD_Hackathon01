package com.tutorhub.service;

import com.tutorhub.exception.ApiException;
import com.tutorhub.model.SessionExtension;
import com.tutorhub.model.TutoringSession;
import java.time.LocalTime;
import java.util.List;
import org.springframework.http.HttpStatus;

final class ShortenedSessionPricing {
  private ShortenedSessionPricing() {}

  static long calculate(TutoringSession session, int actualHours, List<SessionExtension> history) {
    if (history.size() != session.getExtensionCount()) {
      throw unavailablePrice();
    }
    long additionalHours = history.stream().mapToLong(SessionExtension::getExtraHours).sum();
    long recordedFees = history.stream().mapToLong(SessionExtension::getFee).sum();
    if (additionalHours < 0 || additionalHours >= session.getHours() || recordedFees != session.getExtensionFee()) {
      throw unavailablePrice();
    }
    int bookedHours = session.getHours() - (int) additionalHours;
    LocalTime expectedStart = session.getStartTime().plusHours(bookedHours);
    for (SessionExtension extension : history) {
      int hours = extension.getExtraHours();
      LocalTime expectedEnd = expectedStart.plusHours(hours);
      if (hours < 1 || hours > 2 || extension.getFee() < 0 || !expectedEnd.isAfter(expectedStart)
          || !expectedStart.equals(extension.getOldEndTime()) || !expectedEnd.equals(extension.getNewEndTime())) {
        throw unavailablePrice();
      }
      expectedStart = expectedEnd;
    }

    int bookedHoursAttended = Math.min(actualHours, bookedHours);
    int bookedPrice = session.getPrice();
    if (bookedPrice < 0 || (bookedHoursAttended < bookedHours && bookedPrice % bookedHours != 0)) {
      throw unavailablePrice();
    }
    long total = bookedHoursAttended == bookedHours ? bookedPrice : (long) (bookedPrice / bookedHours) * bookedHoursAttended;
    int remainingHours = actualHours - bookedHoursAttended;
    for (SessionExtension extension : history) {
      if (remainingHours == 0) break;
      if (remainingHours < extension.getExtraHours()) {
        return total + firstHourFee(extension);
      }
      total += extension.getFee();
      remainingHours -= extension.getExtraHours();
    }
    return total;
  }

  private static long firstHourFee(SessionExtension extension) {
    // The two-hour tariff is strictly increasing in the original rate. Use the logged fee
    // to recover it, including the per-hour rounding, without consulting the current tutor rate.
    int low = 0;
    int high = extension.getFee() / 2;
    while (low <= high) {
      int rate = low + (high - low) / 2;
      long fee = SessionExtensionPricing.calculateFee(rate, extension.getOldEndTime(), 2);
      if (fee == extension.getFee()) {
        return SessionExtensionPricing.calculateFee(rate, extension.getOldEndTime(), 1);
      }
      if (fee < extension.getFee()) {
        low = rate + 1;
      } else {
        high = rate - 1;
      }
    }
    throw unavailablePrice();
  }

  private static ApiException unavailablePrice() {
    return new ApiException(HttpStatus.CONFLICT, "Historical pricing is incomplete. Verify the recorded charges before completing a shortened session.");
  }
}
