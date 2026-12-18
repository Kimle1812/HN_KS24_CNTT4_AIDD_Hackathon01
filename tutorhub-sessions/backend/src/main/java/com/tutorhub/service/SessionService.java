package com.tutorhub.service;

import com.tutorhub.dto.CreateSessionRequest;
import com.tutorhub.dto.ExtendSessionResponse;
import com.tutorhub.exception.ApiException;
import com.tutorhub.model.SessionExtension;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.Student;
import com.tutorhub.model.Tutor;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.repository.SessionExtensionRepository;
import com.tutorhub.repository.StudentRepository;
import com.tutorhub.repository.TutorRepository;
import com.tutorhub.repository.TutoringSessionRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionService {
  public static final LocalTime OPENING_TIME = LocalTime.of(8, 0);
  public static final LocalTime CLOSING_TIME = LocalTime.of(21, 0);
  public static final int MAX_BOOKED_HOURS = 3;
  private static final int MAX_EXTENSION_COUNT = 2;

  private final TutoringSessionRepository sessionRepository;
  private final TutorRepository tutorRepository;
  private final StudentRepository studentRepository;
  private final SessionExtensionRepository extensionRepository;
  private final String configuredToday;

  public SessionService(
      TutoringSessionRepository sessionRepository,
      TutorRepository tutorRepository,
      StudentRepository studentRepository,
      SessionExtensionRepository extensionRepository,
      @Value("${tutorhub.today}") String configuredToday) {
    this.sessionRepository = sessionRepository;
    this.tutorRepository = tutorRepository;
    this.studentRepository = studentRepository;
    this.extensionRepository = extensionRepository;
    this.configuredToday = configuredToday;
  }

  public LocalDate getToday() {
    return LocalDate.parse(configuredToday);
  }

  public LocalDate parseStrictDate(String rawDate, String fieldName) {
    if (rawDate == null || !rawDate.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " must be a valid YYYY-MM-DD date");
    }
    try {
      return LocalDate.parse(rawDate);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, fieldName + " is not a valid calendar date");
    }
  }

  public List<Tutor> listTutors() {
    return tutorRepository.findAllByOrderByIdAsc();
  }

  public List<Student> listStudents() {
    return studentRepository.findAllByOrderByIdAsc();
  }

  public List<TutoringSession> listSessions(String statusFilter, String studentIdFilter) {
    SessionStatus status = null;
    if (statusFilter != null && !statusFilter.isEmpty()) {
      try {
        status = SessionStatus.valueOf(statusFilter);
      } catch (IllegalArgumentException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid status filter");
      }
    }

    List<TutoringSession> sessions;
    if (studentIdFilter == null) {
      sessions = sessionRepository.findAllByOrderBySessionDateDescStartTimeAscIdAsc();
    } else {
      Long studentId = parseStudentId(studentIdFilter);
      if (!studentRepository.existsById(studentId)) {
        throw new ApiException(HttpStatus.NOT_FOUND, "Student not found");
      }
      sessions = sessionRepository.findByStudentIdOrderBySessionDateDescStartTimeAscIdAsc(studentId);
    }
    if (status != null) {
      final SessionStatus targetStatus = status;
      sessions = sessions.stream().filter(s -> s.getStatus() == targetStatus).toList();
    }
    return sessions;
  }

  private Long parseStudentId(String rawStudentId) {
    if (rawStudentId.matches("[0-9]+")) {
      try {
        long studentId = Long.parseLong(rawStudentId);
        if (studentId > 0) {
          return studentId;
        }
      } catch (NumberFormatException ex) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "studentId must be a positive whole number");
      }
    }
    throw new ApiException(HttpStatus.BAD_REQUEST, "studentId must be a positive whole number");
  }

  @Transactional
  public TutoringSession confirmSession(Long id) {
    if (id <= 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "id must be a positive whole number");
    }

    int updated = sessionRepository.confirmPendingSession(id, getToday());
    TutoringSession session = sessionRepository.findById(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Session not found"));
    if (updated == 0) {
      if (session.getStatus() != SessionStatus.PENDING) {
        throw new ApiException(HttpStatus.CONFLICT, "Only pending sessions can be confirmed");
      }
      throw new ApiException(HttpStatus.CONFLICT, "The session date has already passed");
    }
    return session;
  }

  @Transactional(readOnly = true)
  public List<SessionExtension> getExtensionHistory(Long id) {
    if (id <= 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "id must be a positive whole number");
    }
    if (!sessionRepository.existsById(id)) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Session not found");
    }
    return extensionRepository.findBySessionIdOrderByIdAsc(id);
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public ExtendSessionResponse extendSession(Long id, int extraHours) {
    if (id <= 0) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "id must be a positive whole number");
    }
    if (extraHours < 1 || extraHours > 2) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "extraHours must be 1 or 2");
    }
    Long studentId = sessionRepository.findStudentIdBySessionId(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Session not found"));
    // Every increase to a student's booked hours takes this lock before checking the weekly total.
    Student student = studentRepository.findByIdForUpdate(studentId)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found"));
    TutoringSession session = sessionRepository.findByIdForUpdate(id)
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Session not found"));

    LocalDate today = getToday();
    LocalDate sessionDate = session.getSessionDate();
    if (session.getStatus() != SessionStatus.PENDING && session.getStatus() != SessionStatus.CONFIRMED) {
      throw new ApiException(HttpStatus.CONFLICT, "Only pending or confirmed sessions can be extended");
    }
    if (sessionDate.isBefore(today)) {
      throw new ApiException(HttpStatus.CONFLICT, "The session date has already passed");
    }
    if (session.getExtensionCount() >= MAX_EXTENSION_COUNT) {
      throw new ApiException(HttpStatus.CONFLICT, "Maximum extension limit (2) reached");
    }
    LocalDateTime oldEnd = sessionDate.atTime(session.getStartTime()).plusHours(session.getHours());
    LocalDateTime newEnd = oldEnd.plusHours(extraHours);
    if (newEnd.isAfter(sessionDate.atTime(CLOSING_TIME))) {
      throw new ApiException(HttpStatus.CONFLICT, "The session must end by 21:00");
    }
    if (bookedHoursInWeek(studentId, sessionDate) + extraHours > student.getWeeklyHourLimit()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student weekly hour limit exceeded");
    }

    int hourlyRate = session.getTutor().getHourlyRate();
    long fee = SessionExtensionPricing.calculateFee(hourlyRate, oldEnd.toLocalTime(), extraHours);
    long totalFee = session.getExtensionFee() + fee;
    if (fee < 0 || fee > Integer.MAX_VALUE || totalFee > Integer.MAX_VALUE) {
      throw new ApiException(HttpStatus.CONFLICT, "Extension fee exceeds the supported amount");
    }

    session.setHours(session.getHours() + extraHours);
    session.setExtensionCount(session.getExtensionCount() + 1);
    session.setExtensionFee((int) totalFee);
    sessionRepository.flush();
    extensionRepository.save(new SessionExtension(session, oldEnd.toLocalTime(),
        newEnd.toLocalTime(), extraHours, (int) fee, today));
    return new ExtendSessionResponse(session, (int) fee, extensionRepository.findBySessionIdOrderByIdAsc(id));
  }

  /** Hours of the student's sessions (not CANCELLED) in the Monday-Sunday week of the given date. */
  private long bookedHoursInWeek(Long studentId, LocalDate date) {
    LocalDate weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    LocalDate weekEnd = weekStart.plusDays(6);
    return sessionRepository
        .findByStudentIdAndSessionDateBetweenAndStatusNot(studentId, weekStart, weekEnd, SessionStatus.CANCELLED)
        .stream()
        .mapToLong(TutoringSession::getHours)
        .sum();
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public TutoringSession createSession(CreateSessionRequest request) {
    if (request == null || request.getTutorId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "tutorId is required");
    }
    if (request.getStudentId() == null) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "studentId is required");
    }
    Tutor tutor = tutorRepository.findById(request.getTutorId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Tutor not found"));
    Student student = studentRepository.findByIdForUpdate(request.getStudentId())
        .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Student not found"));
    LocalDate sessionDate = parseStrictDate(request.getSessionDate(), "sessionDate");
    if (sessionDate.isBefore(getToday())) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "sessionDate cannot be in the past");
    }
    String rawStart = request.getStartTime();
    if (rawStart == null || !rawStart.matches("^\\d{2}:00$")) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startTime must be a whole hour HH:00");
    }
    LocalTime startTime;
    try {
      startTime = LocalTime.parse(rawStart);
    } catch (DateTimeParseException ex) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "startTime is not a valid time");
    }
    Integer hours = request.getHours();
    if (hours == null || hours < 1 || hours > MAX_BOOKED_HOURS) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "hours must be 1, 2 or 3");
    }
    if (startTime.isBefore(OPENING_TIME) || startTime.getHour() + hours > CLOSING_TIME.getHour()) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "A session must be between 08:00 and 21:00");
    }
    if (!sessionRepository.findByTutorIdAndSessionDateAndStatusNot(
        tutor.getId(), sessionDate, SessionStatus.CANCELLED).isEmpty()) {
      throw new ApiException(HttpStatus.CONFLICT, "Tutor already has a session on this date");
    }
    if (!sessionRepository.findByStudentIdAndSessionDateAndStatusNot(
        student.getId(), sessionDate, SessionStatus.CANCELLED).isEmpty()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student already has a session on this date");
    }
    if (bookedHoursInWeek(student.getId(), sessionDate) + hours > student.getWeeklyHourLimit()) {
      throw new ApiException(HttpStatus.CONFLICT, "Student weekly hour limit exceeded");
    }

    TutoringSession session = new TutoringSession();
    session.setTutor(tutor);
    session.setStudent(student);
    session.setSessionDate(sessionDate);
    session.setStartTime(startTime);
    session.setHours(hours);
    session.setPrice(hours * tutor.getHourlyRate());
    session.setStatus(SessionStatus.PENDING);
    return sessionRepository.save(session);
  }
}
