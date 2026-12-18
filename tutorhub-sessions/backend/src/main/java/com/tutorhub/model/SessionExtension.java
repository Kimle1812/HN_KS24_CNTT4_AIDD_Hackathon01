package com.tutorhub.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "session_extensions")
public class SessionExtension {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "session_id", nullable = false)
  private TutoringSession session;

  @Column(name = "old_end_time", nullable = false)
  private LocalTime oldEndTime;

  @Column(name = "new_end_time", nullable = false)
  private LocalTime newEndTime;

  @Column(name = "extra_hours", nullable = false)
  private int extraHours;

  @Column(nullable = false)
  private int fee;

  @Column(name = "extended_date", nullable = false)
  private LocalDate extendedDate;

  protected SessionExtension() {}

  public SessionExtension(TutoringSession session, LocalTime oldEndTime, LocalTime newEndTime,
      int extraHours, int fee, LocalDate extendedDate) {
    this.session = session;
    this.oldEndTime = oldEndTime;
    this.newEndTime = newEndTime;
    this.extraHours = extraHours;
    this.fee = fee;
    this.extendedDate = extendedDate;
  }

  public Long getId() { return id; }

  @JsonFormat(pattern = "HH:mm")
  public LocalTime getOldEndTime() { return oldEndTime; }

  @JsonFormat(pattern = "HH:mm")
  public LocalTime getNewEndTime() { return newEndTime; }

  public int getExtraHours() { return extraHours; }

  public int getFee() { return fee; }

  public LocalDate getExtendedDate() { return extendedDate; }
}
