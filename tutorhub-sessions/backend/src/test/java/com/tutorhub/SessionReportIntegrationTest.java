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
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "TUTORHUB_TEST_DB_URL", matches = "jdbc:mysql://.+")
class SessionReportIntegrationTest {
  private static final String REPORT = "/api/sessions/report";
  private static final LocalDate DAY = LocalDate.of(2010, 2, 3);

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

  private Student student;
  private Tutor tutor;

  @BeforeEach
  void createFixtures() {
    Student newStudent = new Student();
    newStudent.setName("Report integration student");
    newStudent.setWeeklyHourLimit(12);
    student = students.save(newStudent);

    Tutor newTutor = new Tutor();
    newTutor.setName("Report integration tutor");
    newTutor.setSubject(Subject.MATH);
    newTutor.setHourlyRate(200_000);
    tutor = tutors.save(newTutor);
  }

  @AfterEach
  void removeFixtures() {
    sql.update("delete from sessions where student_id = ?", student.getId());
    students.deleteById(student.getId());
    tutors.deleteById(tutor.getId());
  }

  @Test
  void roundsExactlyTwelveAndAHalfPercentUpForSingleDay() throws Exception {
    for (int index = 0; index < 7; index++) {
      add(DAY, SessionStatus.COMPLETED, 3_000_000_000L, DAY.plusDays(1));
    }
    add(DAY, SessionStatus.CANCELLED, 100_000, null);
    add(DAY, SessionStatus.PENDING, 200_000, null);
    add(DAY, SessionStatus.CONFIRMED, 300_000, null);
    assertReport(DAY, DAY, """
        {"completedCount":7,"cancelledCount":1,"cancellationRate":13,"revenue":21000000000}
        """);
  }

  @Test
  void usesSessionDateAndIncludesBothEndpoints() throws Exception {
    LocalDate last = DAY.plusDays(1);
    add(DAY.minusDays(1), SessionStatus.COMPLETED, 50_000, DAY);
    add(DAY, SessionStatus.COMPLETED, 123_000, last.plusDays(1));
    add(last, SessionStatus.CANCELLED, 999_000, null);
    add(last.plusDays(1), SessionStatus.CANCELLED, 0, null);
    assertReport(DAY, last, """
        {"completedCount":1,"cancelledCount":1,"cancellationRate":50,"revenue":123000}
        """);
  }

  @Test
  void returnsZerosWithOnlyNonFinalSessions() throws Exception {
    add(DAY, SessionStatus.PENDING, 500_000, null);
    add(DAY, SessionStatus.CONFIRMED, 500_000, null);
    assertReport(DAY, DAY, """
        {"completedCount":0,"cancelledCount":0,"cancellationRate":0,"revenue":0}
        """);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "?from=2010-02-03", "?to=2010-02-03", "?from=&to=2010-02-03",
      "?from=2010-2-03&to=2010-02-03", "?from=2010-02-30&to=2010-03-01",
      "?from=2010-02-04&to=2010-02-03"})
  void rejectsMissingInvalidOrReversedDates(String query) throws Exception {
    ResponseEntity<String> response = http.getForEntity(REPORT + query, String.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(json.readTree(response.getBody()).path("error").isTextual()).isTrue();
  }

  private void assertReport(LocalDate from, LocalDate to, String expected) throws Exception {
    ResponseEntity<String> response = http.getForEntity(REPORT + "?from={from}&to={to}", String.class, from, to);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    JsonNode body = json.readTree(response.getBody());
    JsonNode expectedBody = json.readTree(expected);
    assertThat(body.size()).isEqualTo(expectedBody.size());
    expectedBody.fields().forEachRemaining(entry ->
        assertThat(body.path(entry.getKey()).decimalValue()).isEqualByComparingTo(entry.getValue().decimalValue()));
  }

  private void add(LocalDate date, SessionStatus status, long paidAmount, LocalDate completedDate) {
    TutoringSession session = new TutoringSession();
    session.setTutor(tutor);
    session.setStudent(student);
    session.setSessionDate(date);
    session.setStartTime(LocalTime.of(10, 0));
    session.setHours(2);
    session.setPrice(400_000);
    session.setExtensionFee(50_000);
    session.setPaidAmount(paidAmount);
    session.setStatus(status);
    session.setCompletedDate(completedDate);
    sessions.save(session);
  }
}
