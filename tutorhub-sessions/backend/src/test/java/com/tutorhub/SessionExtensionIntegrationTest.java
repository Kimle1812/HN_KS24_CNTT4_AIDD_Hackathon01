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
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "TUTORHUB_TEST_DB_URL", matches = "jdbc:mysql://.+")
class SessionExtensionIntegrationTest {
  private static final int HOURLY_RATE = 200_001;

  @DynamicPropertySource
  static void useTestDatabase(DynamicPropertyRegistry properties) {
    properties.add("spring.datasource.url", () -> System.getenv("TUTORHUB_TEST_DB_URL"));
    properties.add("spring.datasource.username", () -> System.getenv("TUTORHUB_TEST_DB_USERNAME"));
    properties.add("spring.datasource.password", () -> System.getenv().getOrDefault("TUTORHUB_TEST_DB_PASSWORD", ""));
    properties.add("spring.jpa.hibernate.ddl-auto", () -> "update");
  }

  @Autowired private TestRestTemplate http;
  @Autowired private ObjectMapper json;
  @Autowired private JdbcTemplate sql;
  @Autowired private StudentRepository students;
  @Autowired private TutorRepository tutors;
  @Autowired private TutoringSessionRepository sessions;
  @Value("${tutorhub.today}") private LocalDate today;

  private Student student;
  private Tutor tutor;
  private LocalDate monday;

  @BeforeEach
  void createFixtures() {
    student = new Student();
    student.setName("Extension integration student");
    student.setWeeklyHourLimit(12);
    student.setPoints(30);
    student = students.save(student);

    tutor = new Tutor();
    tutor.setName("Extension integration tutor");
    tutor.setSubject(Subject.MATH);
    tutor.setHourlyRate(HOURLY_RATE);
    tutor = tutors.save(tutor);
    monday = today.plusWeeks(2).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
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
  @ValueSource(strings = {"", "{}", "null", "{\"extraHours\":null}", "{\"extraHours\":\"1\"}",
      "{\"extraHours\":1.0}", "{\"extraHours\":1.5}", "{\"extraHours\":0}", "{\"extraHours\":3}",
      "{\"extraHours\":-1}", "{\"extraHours\":true}", "{\"extraHours\":2147483648}"})
  void rejectsInvalidHoursWithoutWriting(String body) throws Exception {
    long id = createSession(today, 16, 1, SessionStatus.PENDING, 0);
    Map<String, Object> before = snapshot(id);
    assertError(extend(id, body), HttpStatus.BAD_REQUEST);
    assertThat(snapshot(id)).isEqualTo(before);
    assertThat(historyCount(id)).isZero();
  }

  @Test
  void rejectsMissingSession() throws Exception {
    assertError(extend(Long.MAX_VALUE, "{\"extraHours\":1}"), HttpStatus.NOT_FOUND);
    assertError(history(Long.MAX_VALUE), HttpStatus.NOT_FOUND);
  }

  @Test
  void doesNotInventHistoryForLegacyTotals() throws Exception {
    long id = createSession(monday, 10, 3, SessionStatus.PENDING, 1);
    sql.update("update sessions set extension_fee = ? where id = ?", 200_000, id);
    Map<String, Object> before = snapshot(id);

    ResponseEntity<String> result = history(id);
    assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(json.readTree(result.getBody())).isEqualTo(json.readTree("{\"history\":[]}"));
    assertThat(snapshot(id)).isEqualTo(before);
    assertThat(extend(id, "{\"extraHours\":1}").getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(snapshot(id)).containsEntry("extension_count", 2).containsEntry("extension_fee", 400_001);
    assertThat(historyCount(id)).isEqualTo(1);
  }

  @Test
  void savesBothRowsForTodayAndPricesAcrossEveningBoundary() throws Exception {
    long id = createSession(today, 15, 2, SessionStatus.PENDING, 0);
    Map<String, Object> expected = snapshot(id);
    expected.put("hours", 4);
    expected.put("extension_count", 1);
    expected.put("extension_fee", 500_002);

    ResponseEntity<String> result = extend(id, "{\"extraHours\":2}");
    assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode body = json.readTree(result.getBody());
    assertThat(body.path("fee").asInt()).isEqualTo(500_002);
    assertThat(body.at("/session/endTime").asText()).isEqualTo("19:00");
    assertThat(body.path("history").size()).isEqualTo(1);
    assertThat(body.at("/history/0/oldEndTime").asText()).isEqualTo("17:00");
    assertThat(body.at("/history/0/newEndTime").asText()).isEqualTo("19:00");
    assertThat(body.at("/history/0/extendedDate").asText()).isEqualTo(today.toString());
    assertThat(snapshot(id)).isEqualTo(expected);
    assertThat(students.findById(student.getId()).orElseThrow().getPoints()).isEqualTo(30);
    assertThat(sql.queryForMap("""
        select session_id, old_end_time, new_end_time, extra_hours, fee, extended_date
        from session_extensions where session_id = ?
        """, id)).containsEntry("fee", 500_002).containsEntry("extra_hours", 2)
        .containsEntry("extended_date", java.sql.Date.valueOf(today));
  }

  @Test
  void acceptsSecondExtensionEndingExactlyAtClosingTime() throws Exception {
    long id = createSession(monday, 16, 3, SessionStatus.CONFIRMED, 0);
    assertThat(extend(id, "{\"extraHours\":1}").getStatusCode()).isEqualTo(HttpStatus.OK);
    ResponseEntity<String> second = extend(id, "{\"extraHours\":1}");
    assertThat(second.getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode body = json.readTree(second.getBody());
    assertThat(body.at("/session/endTime").asText()).isEqualTo("21:00");
    JsonNode entries = body.path("history");
    assertThat(entries.size()).isEqualTo(2);
    assertThat(entries.path(0).path("id").asLong()).isLessThan(entries.path(1).path("id").asLong());
    assertThat(entries.path(0).path("newEndTime")).isEqualTo(entries.path(1).path("oldEndTime"));
    assertThat(snapshot(id)).containsEntry("hours", 5)
        .containsEntry("extension_count", 2).containsEntry("extension_fee", 600_002);
    assertError(extend(id, "{\"extraHours\":1}"), HttpStatus.CONFLICT);
    assertThat(historyCount(id)).isEqualTo(2);
    assertThat(json.readTree(history(id).getBody()).path("history")).isEqualTo(entries);
  }

  @Test
  void rejectsPastClosedAndOvernightSessions() throws Exception {
    long[] rejectedIds = {
        createSession(today.minusDays(1), 10, 1, SessionStatus.PENDING, 0),
        createSession(monday, 10, 1, SessionStatus.COMPLETED, 0),
        createSession(monday, 10, 1, SessionStatus.CANCELLED, 0),
        createSession(monday, 19, 1, SessionStatus.CONFIRMED, 0),
        createSession(monday, 20, 3, SessionStatus.CONFIRMED, 0)
    };
    for (long id : rejectedIds) {
      Map<String, Object> before = snapshot(id);
      assertError(extend(id, "{\"extraHours\":2}"), HttpStatus.CONFLICT);
      assertThat(snapshot(id)).isEqualTo(before);
      assertThat(historyCount(id)).isZero();
    }
  }

  @Test
  void countsEachActiveSessionOnceAndUsesMondayThroughSunday() throws Exception {
    setWeeklyLimit(7);
    createSession(monday.minusDays(1), 10, 3, SessionStatus.CONFIRMED, 0);
    createSession(monday, 10, 2, SessionStatus.COMPLETED, 0);
    createSession(monday.plusDays(2), 10, 1, SessionStatus.CONFIRMED, 0);
    createSession(monday.plusDays(3), 10, 3, SessionStatus.CANCELLED, 0);
    createSession(monday.plusWeeks(1), 10, 3, SessionStatus.PENDING, 0);
    long sunday = createSession(monday.plusDays(6), 10, 2, SessionStatus.PENDING, 0);

    assertThat(extend(sunday, "{\"extraHours\":2}").getStatusCode()).isEqualTo(HttpStatus.OK);
    Map<String, Object> atLimit = snapshot(sunday);
    ResponseEntity<String> overLimit = extend(sunday, "{\"extraHours\":1}");
    assertError(overLimit, HttpStatus.CONFLICT);
    assertThat(json.readTree(overLimit.getBody()).path("error").asText()).contains("weekly hour limit");
    assertThat(snapshot(sunday)).isEqualTo(atLimit);
    assertThat(historyCount(sunday)).isEqualTo(1);
  }

  @Test
  void serializesConcurrentExtensionsOnSameSession() {
    long id = createSession(monday, 10, 2, SessionStatus.CONFIRMED, 1);
    assertOneSuccess(race(() -> extend(id, "{\"extraHours\":1}"), () -> extend(id, "{\"extraHours\":1}")),
        HttpStatus.OK);
    assertThat(snapshot(id)).containsEntry("hours", 3).containsEntry("extension_count", 2);
    assertThat(historyCount(id)).isEqualTo(1);
  }

  @Test
  void serializesExtensionsOnDifferentSessionsForSameStudent() {
    setWeeklyLimit(5);
    long first = createSession(monday, 10, 2, SessionStatus.PENDING, 0);
    long second = createSession(monday.plusDays(1), 10, 2, SessionStatus.CONFIRMED, 0);
    assertOneSuccess(race(() -> extend(first, "{\"extraHours\":1}"), () -> extend(second, "{\"extraHours\":1}")),
        HttpStatus.OK);
    assertThat(totalBookedHours()).isEqualTo(5);
    assertThat(historyCount(first) + historyCount(second)).isEqualTo(1);
  }

  @Test
  void serializesBookingAndExtensionForSameStudent() {
    setWeeklyLimit(3);
    long id = createSession(monday, 10, 2, SessionStatus.PENDING, 0);
    String booking = """
        {"tutorId":%d,"studentId":%d,"sessionDate":"%s","startTime":"10:00","hours":1}
        """.formatted(tutor.getId(), student.getId(), monday.plusDays(1));
    var results = race(() -> extend(id, "{\"extraHours\":1}"), () -> post("/api/sessions", booking));
    assertThat(results.stream().filter(response -> response.getStatusCode().is2xxSuccessful()).count()).isEqualTo(1);
    assertThat(results.stream().filter(response -> response.getStatusCode() == HttpStatus.CONFLICT).count()).isEqualTo(1);
    assertThat(totalBookedHours()).isEqualTo(3);
  }

  @Test
  void rollsBackSessionUpdateWhenHistoryInsertFails() {
    long id = createSession(monday, 10, 1, SessionStatus.PENDING, 0);
    Map<String, Object> before = snapshot(id);
    String trigger = "reject_extension_history_" + id;
    sql.execute("""
        create trigger %s before insert on session_extensions for each row
        begin
          if new.session_id = %d then
            signal sqlstate '45000' set message_text = 'History insert rejected by integration test';
          end if;
        end
        """.formatted(trigger, id));
    try {
      assertThat(extend(id, "{\"extraHours\":1}").getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
      assertThat(snapshot(id)).isEqualTo(before);
      assertThat(historyCount(id)).isZero();
    } finally {
      sql.execute("drop trigger " + trigger);
    }
  }

  private long createSession(LocalDate date, int hour, int hours, SessionStatus status, int extensionCount) {
    TutoringSession session = new TutoringSession();
    session.setTutor(tutor);
    session.setStudent(student);
    session.setSessionDate(date);
    session.setStartTime(LocalTime.of(hour, 0));
    session.setHours(hours);
    session.setPrice(hours * HOURLY_RATE);
    session.setStatus(status);
    session.setExtensionCount(extensionCount);
    return sessions.save(session).getId();
  }

  private void setWeeklyLimit(int limit) {
    student.setWeeklyHourLimit(limit);
    student = students.save(student);
  }

  private ResponseEntity<String> extend(long id, String body) {
    return post("/api/sessions/" + id + "/extensions", body);
  }

  private ResponseEntity<String> history(long id) {
    return http.getForEntity("/api/sessions/" + id + "/extensions", String.class);
  }

  private ResponseEntity<String> post(String path, String body) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    return http.postForEntity(path, new HttpEntity<>(body, headers), String.class);
  }

  private void assertError(ResponseEntity<String> result, HttpStatus status) throws Exception {
    assertThat(result.getStatusCode()).isEqualTo(status);
    assertThat(json.readTree(result.getBody()).path("error").isTextual()).isTrue();
  }

  private Map<String, Object> snapshot(long id) {
    return sql.queryForMap("select * from sessions where id = ?", id);
  }

  private int historyCount(long id) {
    return sql.queryForObject("select count(*) from session_extensions where session_id = ?", Integer.class, id);
  }

  private int totalBookedHours() {
    return sql.queryForObject("select sum(hours) from sessions where student_id = ?", Integer.class, student.getId());
  }

  private List<ResponseEntity<String>> race(Supplier<ResponseEntity<String>> first,
      Supplier<ResponseEntity<String>> second) {
    CountDownLatch start = new CountDownLatch(1);
    var firstResult = concurrently(start, first);
    var secondResult = concurrently(start, second);
    start.countDown();
    return List.of(firstResult.join(), secondResult.join());
  }

  private CompletableFuture<ResponseEntity<String>> concurrently(CountDownLatch start,
      Supplier<ResponseEntity<String>> request) {
    return CompletableFuture.supplyAsync(() -> {
      try {
        start.await();
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException(ex);
      }
      return request.get();
    });
  }

  private void assertOneSuccess(List<ResponseEntity<String>> results, HttpStatus expected) {
    assertThat(results).extracting(ResponseEntity::getStatusCode)
        .containsExactlyInAnyOrder(expected, HttpStatus.CONFLICT);
  }
}
