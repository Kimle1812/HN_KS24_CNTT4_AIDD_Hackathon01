package com.tutorhub.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.tutorhub.dto.CompleteSessionResponse;
import com.tutorhub.dto.CreateSessionRequest;
import com.tutorhub.dto.ExtendSessionRequest;
import com.tutorhub.dto.ExtendSessionResponse;
import com.tutorhub.dto.SessionCompletionPreview;
import com.tutorhub.dto.SessionReportResponse;
import com.tutorhub.exception.ApiException;
import com.tutorhub.model.SessionExtension;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.service.SessionService;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sessions")
public class SessionController {
  private final SessionService sessionService;

  public SessionController(SessionService sessionService) {
    this.sessionService = sessionService;
  }

  @GetMapping
  public Map<String, List<TutoringSession>> listSessions(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String studentId) {
    return Map.of("sessions", sessionService.listSessions(status, studentId));
  }

  @GetMapping("/report")
  public SessionReportResponse getReport(
      @RequestParam(required = false) String from, @RequestParam(required = false) String to) {
    return sessionService.getReport(from, to);
  }

  @PostMapping
  public ResponseEntity<Map<String, TutoringSession>> createSession(@RequestBody CreateSessionRequest request) {
    TutoringSession created = sessionService.createSession(request);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("session", created));
  }

  @PatchMapping("/{id}/confirm")
  public Map<String, TutoringSession> confirmSession(@PathVariable Long id) {
    return Map.of("session", sessionService.confirmSession(id));
  }

  @GetMapping("/{id}/completion-preview")
  public SessionCompletionPreview getCompletionPreview(
      @PathVariable Long id, @RequestParam(required = false) Integer actualHours) {
    return sessionService.getCompletionPreview(id, actualHours);
  }

  @PatchMapping("/{id}/complete")
  public CompleteSessionResponse completeSession(
      @PathVariable Long id, @RequestBody(required = false) JsonNode request) {
    if (request != null && !request.isObject()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "Request body must be a JSON object");
    }
    JsonNode pointsUsed = request == null ? null : request.get("pointsUsed");
    if (pointsUsed != null && !pointsUsed.isIntegralNumber()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "pointsUsed must be a non-negative whole number");
    }
    JsonNode actualHours = request == null ? null : request.get("actualHours");
    if (actualHours != null && (!actualHours.isIntegralNumber() || !actualHours.canConvertToInt())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "actualHours must be a whole number from 1 to the booked hours");
    }
    return sessionService.completeSession(id, pointsUsed == null ? BigInteger.ZERO : pointsUsed.bigIntegerValue(),
        actualHours == null ? null : actualHours.intValue());
  }

  @GetMapping("/{id}/extensions")
  public Map<String, List<SessionExtension>> extensionHistory(@PathVariable Long id) {
    return Map.of("history", sessionService.getExtensionHistory(id));
  }

  @PostMapping("/{id}/extensions")
  public ExtendSessionResponse extendSession(@PathVariable Long id, @RequestBody ExtendSessionRequest request) {
    var extraHours = request.extraHours();
    if (extraHours == null || !extraHours.isIntegralNumber() || !extraHours.canConvertToInt()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraHours must be 1 or 2");
    }
    return sessionService.extendSession(id, extraHours.intValue());
  }
}
