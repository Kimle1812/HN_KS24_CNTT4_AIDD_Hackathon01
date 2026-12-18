package com.tutorhub.repository;

import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.TutoringSession;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TutoringSessionRepository extends JpaRepository<TutoringSession, Long> {
  List<TutoringSession> findAllByOrderBySessionDateDescStartTimeAscIdAsc();

  List<TutoringSession> findByStudentIdOrderBySessionDateDescStartTimeAscIdAsc(Long studentId);

  @Modifying
  @Query("""
      update TutoringSession s set s.status = com.tutorhub.model.SessionStatus.CONFIRMED
      where s.id = :id and s.status = com.tutorhub.model.SessionStatus.PENDING and s.sessionDate >= :today
      """)
  int confirmPendingSession(@Param("id") Long id, @Param("today") LocalDate today);

  List<TutoringSession> findByTutorIdAndSessionDateAndStatusNot(Long tutorId, LocalDate sessionDate, SessionStatus status);

  List<TutoringSession> findByStudentIdAndSessionDateAndStatusNot(Long studentId, LocalDate sessionDate, SessionStatus status);

  List<TutoringSession> findByStudentIdAndSessionDateBetweenAndStatusNot(
      Long studentId, LocalDate from, LocalDate to, SessionStatus status);
}
