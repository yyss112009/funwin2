package com.funwindo.domain.entity;

import com.funwindo.domain.enums.CheckInResult;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "check_ins")
public class CheckIn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "ticket_id")
    private Ticket ticket;

    @Column(nullable = false, length = 80)
    private String staffUsername;

    @Column(nullable = false)
    private Instant checkedInAt = Instant.now();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private CheckInResult result;

    @Column(length = 120)
    private String deviceReference;

    @Column(length = 300)
    private String notes;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Ticket getTicket() { return ticket; }
    public void setTicket(Ticket ticket) { this.ticket = ticket; }
    public String getStaffUsername() { return staffUsername; }
    public void setStaffUsername(String staffUsername) { this.staffUsername = staffUsername; }
    public Instant getCheckedInAt() { return checkedInAt; }
    public void setCheckedInAt(Instant checkedInAt) { this.checkedInAt = checkedInAt; }
    public CheckInResult getResult() { return result; }
    public void setResult(CheckInResult result) { this.result = result; }
    public String getDeviceReference() { return deviceReference; }
    public void setDeviceReference(String deviceReference) { this.deviceReference = deviceReference; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
