package com.funwindo.domain.entity;

import com.funwindo.domain.enums.AuthorizationStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "organizers")
public class Organizer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160)
    private String legalName;

    @Column(nullable = false, length = 160)
    private String brandName;

    @Column(nullable = false, length = 120)
    private String authorizedContactName;

    @Column(nullable = false, length = 160)
    private String contactEmail;

    @Column(nullable = false, length = 24)
    private String contactPhone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AuthorizationStatus authorizationStatus = AuthorizationStatus.AUTHORIZED;

    @Column(length = 120)
    private String writtenAuthorizationRef;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal commissionRatePercent = new BigDecimal("12.00");

    @Column(length = 64)
    private String kycStatus = "VERIFIED";

    @Column(length = 160)
    private String settlementBankMasked;

    @Column(length = 32)
    private String gstNumber;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getLegalName() { return legalName; }
    public void setLegalName(String legalName) { this.legalName = legalName; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public String getAuthorizedContactName() { return authorizedContactName; }
    public void setAuthorizedContactName(String authorizedContactName) { this.authorizedContactName = authorizedContactName; }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public AuthorizationStatus getAuthorizationStatus() { return authorizationStatus; }
    public void setAuthorizationStatus(AuthorizationStatus authorizationStatus) { this.authorizationStatus = authorizationStatus; }
    public String getWrittenAuthorizationRef() { return writtenAuthorizationRef; }
    public void setWrittenAuthorizationRef(String writtenAuthorizationRef) { this.writtenAuthorizationRef = writtenAuthorizationRef; }
    public BigDecimal getCommissionRatePercent() { return commissionRatePercent; }
    public void setCommissionRatePercent(BigDecimal commissionRatePercent) { this.commissionRatePercent = commissionRatePercent; }
    public String getKycStatus() { return kycStatus; }
    public void setKycStatus(String kycStatus) { this.kycStatus = kycStatus; }
    public String getSettlementBankMasked() { return settlementBankMasked; }
    public void setSettlementBankMasked(String settlementBankMasked) { this.settlementBankMasked = settlementBankMasked; }
    public String getGstNumber() { return gstNumber; }
    public void setGstNumber(String gstNumber) { this.gstNumber = gstNumber; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
