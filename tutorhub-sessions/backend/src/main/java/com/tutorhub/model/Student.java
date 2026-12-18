package com.tutorhub.model;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "students")
public class Student {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 100)
  private String name;

  @Column(name = "weekly_hour_limit", nullable = false)
  private int weeklyHourLimit;

  @Column(nullable = false)
  @ColumnDefault("0")
  private long points;

  public Long getId() { return id; }
  public void setId(Long id) { this.id = id; }

  public String getName() { return name; }
  public void setName(String name) { this.name = name; }

  public int getWeeklyHourLimit() { return weeklyHourLimit; }
  public void setWeeklyHourLimit(int weeklyHourLimit) { this.weeklyHourLimit = weeklyHourLimit; }

  public long getPoints() { return points; }
  public void setPoints(long points) { this.points = points; }
}
