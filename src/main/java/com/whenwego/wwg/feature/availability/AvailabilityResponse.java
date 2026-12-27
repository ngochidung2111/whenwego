package com.whenwego.wwg.feature.availability;

import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonIgnore;

import com.whenwego.wwg.feature.event.Event;
import com.whenwego.wwg.feature.participation.EventMember;
import com.whenwego.wwg.shared.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "availability_responses", indexes = @Index(name = "ix_availability_event_date_slot", columnList = "event_id,date,slot"), uniqueConstraints = @UniqueConstraint(name = "uk_availability_member_date_slot", columnNames = {
        "event_member_id", "date", "slot" }))
public class AvailabilityResponse extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_member_id", nullable = false)
    private EventMember eventMember;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false, length = 16)
    private String slot = "all_day";

    @Column(nullable = false, length = 16)
    private String status;

    @Column(columnDefinition = "TEXT")
    private String note;

    protected AvailabilityResponse() {}

    public AvailabilityResponse(Event event, EventMember eventMember, LocalDate date, String slot, String status, String note) {
        this.event = event; this.eventMember = eventMember; this.date = date;
        this.slot = slot; this.status = status; this.note = note;
    }
    @JsonIgnore public Event getEvent() { return event; }
    @JsonIgnore public EventMember getEventMember() { return eventMember; }
    public java.util.UUID getEventId() { return event != null ? event.getId() : null; }
    public java.util.UUID getEventMemberId() { return eventMember != null ? eventMember.getId() : null; }
    public java.util.UUID getParticipantId() { return eventMember != null ? eventMember.getId() : null; }
    public LocalDate getDate() { return date; }
    public String getSlot() { return slot; }
    public String getStatus() { return status; }
    public String getNote() { return note; }
    public void update(String status, String note) { this.status = status; this.note = note; }
}