package com.tutorhub.repository;

import com.tutorhub.model.SessionStatus;
import com.tutorhub.model.TutoringSession;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TutoringSessionRepository extends JpaRepository<TutoringSession, Long> {
  List<TutoringSession> findAllByOrderBySessionDateDescStartTimeAscIdAsc();

  List<TutoringSession> findByStudentIdOrderBySessionDateDescStartTimeAscIdAsc(Long studentId);

  @Query(value = """
      select count(case when status = 'COMPLETED' then 1 end) as completedCount,
             count(case when status = 'CANCELLED' then 1 end) as cancelledCount,
             coalesce(sum(case when status = 'COMPLETED' then paid_amount else 0 end), 0) as revenue
      from sessions
      where session_date between :from and :to and status in ('COMPLETED', 'CANCELLED')
      """, nativeQuery = true)
  ReportTotals summarizeReport(@Param("from") LocalDate from, @Param("to") LocalDate to);

  interface ReportTotals {
    long getCompletedCount();
    long getCancelledCount();
    BigDecimal getRevenue();
  }

  @Query("select s.student.id from TutoringSession s where s.id = :id")
  Optional<Long> findStudentIdBySessionId(@Param("id") Long id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from TutoringSession s where s.id = :id")
  Optional<TutoringSession> findByIdForUpdate(@Param("id") Long id);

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
