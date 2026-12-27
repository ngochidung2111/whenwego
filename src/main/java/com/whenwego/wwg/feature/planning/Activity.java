package com.whenwego.wwg.feature.planning;

import java.time.LocalDate;
import java.time.LocalTime;

import com.whenwego.wwg.feature.event.Event;
import com.whenwego.wwg.shared.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "activities")
public class Activity extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "activity_date")
    private LocalDate activityDate;

    @Column(name = "event_day")
    private Integer eventDay;

    @Column(name = "start_time")
    private LocalTime startTime;

    @Column(name = "end_time")
    private LocalTime endTime;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected Activity() {
    }

    public Activity(Event event, String title, LocalDate activityDate, Integer eventDay,
            LocalTime startTime, LocalTime endTime, String notes, int sortOrder) {
        this.event = event;
        this.title = title;
        this.activityDate = activityDate;
        this.eventDay = eventDay;
        this.startTime = startTime;
        this.endTime = endTime;
        this.notes = notes;
        this.sortOrder = sortOrder;
    }

    public Event getEvent() { return event; }
    public String getTitle() { return title; }
    public LocalDate getActivityDate() { return activityDate; }
    public Integer getEventDay() { return eventDay; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
    public String getNotes() { return notes; }
    public int getSortOrder() { return sortOrder; }

    public void update(String title, LocalDate activityDate, Integer eventDay,
            LocalTime startTime, LocalTime endTime, String notes, int sortOrder) {
        this.title = title;
        this.activityDate = activityDate;
        this.eventDay = eventDay;
        this.startTime = startTime;
        this.endTime = endTime;
        this.notes = notes;
        this.sortOrder = sortOrder;
    }
}
