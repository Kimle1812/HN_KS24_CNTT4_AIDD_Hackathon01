package com.tutorhub;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.Student;
import com.tutorhub.model.Subject;
import com.tutorhub.model.Tutor;
import com.tutorhub.model.TutoringSession;
import com.tutorhub.repository.StudentRepository;
import com.tutorhub.repository.TutorRepository;
import com.tutorhub.repository.TutoringSessionRepository;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "TUTORHUB_TEST_DB_URL", matches = "jdbc:mysql://.+")
class SessionCompletionIntegrationTest {
  @DynamicPropertySource
  static void useTestDatabase(DynamicPropertyRegistry properties) {
    properties.add("spring.datasource.url", () -> System.getenv("TUTORHUB_TEST_DB_URL"));
    properties.add("spring.datasource.username", () -> System.getenv("TUTORHUB_TEST_DB_USERNAME"));
    properties.add("spring.datasource.password", () -> System.getenv().getOrDefault("TUTORHUB_TEST_DB_PASSWORD", ""));
    properties.add("spring.jpa.hibernate.ddl-auto", () -> "update");
  }

  private final HttpClient http = HttpClient.newHttpClient();
  @LocalServerPort private int port;
  @Autowired private ObjectMapper json;
  @Autowired private JdbcTemplate sql;
  @Autowired private StudentRepository students;
  @Autowired private TutorRepository tutors;
  @Autowired private TutoringSessionRepository sessions;
  @Value("${tutorhub.today}") private LocalDate today;

  private Student student;
  private Tutor tutor;

  @BeforeEach
  void createFixtures() {
    student = new Student();
    student.setName("Completion integration student");
    student.setWeeklyHourLimit(12);
    student.setPoints(40);
    student = students.save(student);

    tutor = new Tutor();
    tutor.setName("Completion integration tutor");
    tutor.setSubject(Subject.MATH);
    tutor.setHourlyRate(200_000);
    tutor = tutors.save(tutor);
  }

  @AfterEach
  void removeFixtures() {
    sql.update("""
        delete e from session_extensions e join sessions s on e.session_id = s.id
        where s.student_id = ?
        """, student.getId());
    sql.update("delete from sessions where student_id = ?", student.getId());
    students.deleteById(student.getId());
    tutors.deleteById(tutor.getId());
  }

  @ParameterizedTest
  @ValueSource(strings = {"{\"pointsUsed\":-1}", "{\"pointsUsed\":1.0}", "{\"pointsUsed\":1.5}",
      "{\"pointsUsed\":\"1\"}", "{\"pointsUsed\":true}", "{\"pointsUsed\":null}", "null", "[]"})
  void rejectsInvalidInputWithoutWriting(String body) throws Exception {
    long id = createSession(today, SessionStatus.CONFIRMED, 200_000, 0);
    Map<String, Object> before = snapshot(id);
    assertError(complete(id, body), HttpStatus.BAD_REQUEST);
    assertThat(snapshot(id)).isEqualTo(before);
    assertThat(balance()).isEqualTo(40L);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "{}"})
  void defaultsOmittedPointsToZero(String body) throws Exception {
    long id = createSession(today, SessionStatus.CONFIRMED, 200_000, 30_000);
    assertPayment(complete(id, body), 0, 230_000L, 23, 63L);
    assertThat(snapshot(id)).containsEntry("points_used", 0).containsEntry("paid_amount", 230_000L)
        .containsEntry("actual_hours", 1).containsEntry("adjusted_total", 230_000L);
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "3", "1.5", "1.0", "null", "\"1\""})
  void rejectsInvalidActualHours(String value) throws Exception {
    long id = createSession(today, SessionStatus.CONFIRMED, 400_000, 0);
    sql.update("update sessions set hours = 2 where id = ?", id);
    Map<String, Object> before = snapshot(id);
    assertError(complete(id, "{\"actualHours\":" + value + "}"), HttpStatus.BAD_REQUEST);
    assertThat(snapshot(id)).isEqualTo(before);
  }

  @Test
  void chargesOnlyAttendedBookedHoursAndUsesAdjustedPointsCap() throws Exception {
    student.setPoints(120);
    students.save(student);
    long id = createSession(today, SessionStatus.CONFIRMED, 400_000, 0);
    sql.update("update sessions set hours = 2 where id = ?", id);
    assertError(complete(id, "{\"actualHours\":1,\"pointsUsed\":61}"), HttpStatus.CONFLICT);
    assertPayment(complete(id, "{\"actualHours\":1,\"pointsUsed\":0}"), 0, 200_000L, 20, 140L);
    assertThat(snapshot(id)).containsEntry("price", 400_000).containsEntry("hours", 2)
        .containsEntry("actual_hours", 1).containsEntry("adjusted_total", 200_000L);
  }

  @Test
  void previewsTheShortenedChargeAndUsableBalanceWithoutWriting() throws Exception {
    long id = createSession(today, SessionStatus.CONFIRMED, 400_000, 0);
    sql.update("update sessions set hours = 2 where id = ?", id);
    Map<String, Object> before = snapshot(id);

    var response = send(HttpMethod.GET, "/api/sessions/" + id + "/completion-preview?actualHours=1", "");

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode preview = json.readTree(response.getBody());
    assertThat(preview.path("actualHours").asInt()).isEqualTo(1);
    assertThat(preview.path("adjustedTotal").asLong()).isEqualTo(200_000L);
    assertThat(preview.path("maxPoints").asLong()).isEqualTo(40L);
    assertThat(snapshot(id)).isEqualTo(before);
    assertThat(balance()).isEqualTo(40L);
  }

  @Test
  void chargesOnlyTheFirstAttendedExtensionHourAcrossEveningBoundary() throws Exception {
    tutor.setHourlyRate(200_001);
    tutors.save(tutor);
    long id = createSession(today, SessionStatus.CONFIRMED, 200_001, 0);
    sql.update("update sessions set start_time = '16:00:00' where id = ?", id);
    assertThat(send(HttpMethod.POST, "/api/sessions/" + id + "/extensions", "{\"extraHours\":2}")
        .getStatusCode()).isEqualTo(HttpStatus.OK);

    tutor.setHourlyRate(999_999);
    tutors.save(tutor);
    assertPayment(complete(id, "{\"actualHours\":2}"), 0, 400_002L, 40, 80L);
    assertThat(snapshot(id)).containsEntry("price", 200_001).containsEntry("hours", 3)
        .containsEntry("extension_fee", 500_002).containsEntry("adjusted_total", 400_002L);
  }

  @Test
  void refusesShorteningWithoutHistoricalBreakdownButPreservesFullCharge() throws Exception {
    long id = createSession(today, SessionStatus.CONFIRMED, 200_000, 300_000);
    sql.update("update sessions set hours = 2, extension_count = 1 where id = ?", id);
    Map<String, Object> before = snapshot(id);
    ResponseEntity<String> shortened = complete(id, "{\"actualHours\":1}");
    assertError(shortened, HttpStatus.CONFLICT);
    assertThat(json.readTree(shortened.getBody()).path("error").asText()).contains("Historical pricing");
    assertThat(snapshot(id)).isEqualTo(before);
    assertPayment(complete(id, "{}"), 0, 500_000L, 50, 90L);
  }

  @Test
  void usesExactCapAndRejectsFurtherChangesAfterCompletion() throws Exception {
    student.setPoints(150);
    students.save(student);
    long id = createSession(today.minusDays(1), SessionStatus.CONFIRMED, 350_000, 50_000);
    assertPayment(complete(id, "{\"pointsUsed\":120}"), 120, 280_000L, 28, 58L);

    Map<String, Object> after = snapshot(id);
    assertThat(after).containsEntry("status", "COMPLETED").containsEntry("price", 350_000)
        .containsEntry("extension_fee", 50_000).containsEntry("completed_date", java.sql.Date.valueOf(today));
    assertError(complete(id, "{\"pointsUsed\":120}"), HttpStatus.CONFLICT);
    assertError(send(HttpMethod.PATCH, "/api/sessions/" + id + "/confirm", ""), HttpStatus.CONFLICT);
    assertError(send(HttpMethod.POST, "/api/sessions/" + id + "/extensions", "{\"extraHours\":1}"), HttpStatus.CONFLICT);
    assertThat(snapshot(id)).isEqualTo(after);
    assertThat(balance()).isEqualTo(58L);
  }

  @Test
  void rejectsPointsAboveBalanceOrCapAndInvalidSessionStates() throws Exception {
    long eligible = createSession(today, SessionStatus.CONFIRMED, 200_000, 0);
    Map<String, Object> before = snapshot(eligible);
    assertError(complete(eligible, "{\"pointsUsed\":41}"), HttpStatus.CONFLICT);
    assertError(complete(eligible, "{\"pointsUsed\":61}"), HttpStatus.CONFLICT);
    assertError(complete(eligible, "{\"pointsUsed\":9223372036854775808}"), HttpStatus.CONFLICT);
    assertError(complete(Long.MAX_VALUE, "{}"), HttpStatus.NOT_FOUND);
    assertError(complete(createSession(today.plusDays(1), SessionStatus.CONFIRMED, 200_000, 0), "{}"),
        HttpStatus.CONFLICT);
    for (SessionStatus status : List.of(SessionStatus.PENDING, SessionStatus.CANCELLED, SessionStatus.COMPLETED)) {
      assertError(complete(createSession(today, status, 200_000, 0), "{}"), HttpStatus.CONFLICT);
    }
    assertThat(snapshot(eligible)).isEqualTo(before);
    assertThat(balance()).isEqualTo(40L);
  }

  @Test
  void serializesConcurrentCompletionOfSameSession() {
    long id = createSession(today, SessionStatus.CONFIRMED, 200_000, 0);
    var first = CompletableFuture.supplyAsync(() -> complete(id, "{}"));
    var second = CompletableFuture.supplyAsync(() -> complete(id, "{}"));
    assertThat(List.of(first.join(), second.join())).extracting(ResponseEntity::getStatusCode)
        .containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
    assertThat(balance()).isEqualTo(60L);
  }

  @Test
  void serializesRedemptionsByStudentAcrossSessions() {
    long firstId = createSession(today.minusDays(1), SessionStatus.CONFIRMED, 200_000, 0);
    long secondId = createSession(today, SessionStatus.CONFIRMED, 200_000, 0);
    var first = CompletableFuture.supplyAsync(() -> complete(firstId, "{\"pointsUsed\":40}"));
    var second = CompletableFuture.supplyAsync(() -> complete(secondId, "{\"pointsUsed\":40}"));
    assertThat(List.of(first.join(), second.join())).extracting(ResponseEntity::getStatusCode)
        .containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
    assertThat(balance()).isEqualTo(16L);
  }

  @Test
  void persistsAmountsAndBalancesLargerThanInt() throws Exception {
    student.setPoints(Integer.MAX_VALUE);
    students.save(student);
    long id = createSession(today, SessionStatus.CONFIRMED, Integer.MAX_VALUE, Integer.MAX_VALUE);
    assertPayment(complete(id, "{}"), 0, 4_294_967_294L, 429_496, 2_147_913_143L);
    assertThat(snapshot(id)).containsEntry("paid_amount", 4_294_967_294L);
    assertThat(balance()).isEqualTo(2_147_913_143L);
  }

  @Test
  void rollsBackSessionWhenUpdatingStudentPointsFails() {
    long id = createSession(today, SessionStatus.CONFIRMED, 200_000, 0);
    Map<String, Object> before = snapshot(id);
    String trigger = "reject_completion_points_" + student.getId();
    sql.execute("""
        create trigger %s before update on students for each row
        begin
          if old.id = %d then
            signal sqlstate '45000' set message_text = 'Point update rejected by integration test';
          end if;
        end
        """.formatted(trigger, student.getId()));
    try {
      assertThat(complete(id, "{\"pointsUsed\":40}").getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
      assertThat(snapshot(id)).isEqualTo(before);
      assertThat(balance()).isEqualTo(40L);
    } finally {
      sql.execute("drop trigger " + trigger);
    }
  }

  private long createSession(LocalDate date, SessionStatus status, int price, int extensionFee) {
    TutoringSession session = new TutoringSession();
    session.setTutor(tutor);
    session.setStudent(student);
    session.setSessionDate(date);
    session.setStartTime(LocalTime.of(10, 0));
    session.setHours(1);
    session.setPrice(price);
    session.setExtensionFee(extensionFee);
    session.setStatus(status);
    return sessions.save(session).getId();
  }

  private ResponseEntity<String> complete(long id, String body) {
    return send(HttpMethod.PATCH, "/api/sessions/" + id + "/complete", body);
  }

  private ResponseEntity<String> send(HttpMethod method, String route, String body) {
    HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + route))
        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
        .method(method.name(), HttpRequest.BodyPublishers.ofString(body))
        .build();
    try {
      HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
      return ResponseEntity.status(response.statusCode()).body(response.body());
    } catch (IOException ex) {
      throw new IllegalStateException(ex);
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException(ex);
    }
  }

  private void assertError(ResponseEntity<String> response, HttpStatus expected) throws Exception {
    assertThat(response.getStatusCode()).isEqualTo(expected);
    assertThat(json.readTree(response.getBody()).path("error").isTextual()).isTrue();
  }

  private void assertPayment(ResponseEntity<String> response, int used, long paid, int earned,
      long studentPoints) throws Exception {
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode body = json.readTree(response.getBody());
    assertThat(body.at("/session/status").asText()).isEqualTo("COMPLETED");
    assertThat(body.at("/session/pointsUsed").asInt()).isEqualTo(used);
    assertThat(body.at("/session/paidAmount").asLong()).isEqualTo(paid);
    assertThat(body.at("/session/pointsEarned").asInt()).isEqualTo(earned);
    assertThat(body.path("studentPoints").asLong()).isEqualTo(studentPoints);
  }

  private Map<String, Object> snapshot(long id) {
    return sql.queryForMap("select * from sessions where id = ?", id);
  }

  private long balance() {
    return sql.queryForObject("select points from students where id = ?", Long.class, student.getId());
  }
}
