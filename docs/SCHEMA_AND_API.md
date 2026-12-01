# FunWindo Database Schema, API Endpoints & Deployment Guide

## 1. Core Data Entities (Extensible Multi-Category Architecture)

- `categories` & `subcategories`: Data-driven marketplace taxonomy (`Events` active; `Stays`, `Adventure`, `Experiences` prepared as `COMING_SOON`).
- `locations`: Configurable city & locality filters (`Pune`, `Hinjawadi`, `Wakad`, `Baner`, `Viman Nagar`).
- `organizers`: Provider/organizer legal name, authorized contact, written authorization reference, commission rate %, KYC status, masked settlement bank, GSTIN.
- `listings`: Common reusable listing model supporting `booking_type` (`FIXED_TICKET`, `DATE_BASED_STAY`, `TIME_SLOT_ACTIVITY`, `PACKAGE_VOUCHER`, `ENQUIRY`), `category_attributes_json`, venue, schedule, SEO/OG metadata, and fee/tax configuration.
- `ticket_types`: SKU, category group, unit price, `total_inventory`, `remaining_inventory`, `reserved_inventory`, min/max per order, inclusions.
- `customers`: Shared customer profile (`full_name`, `mobile_number`, `email`, `whatsapp_opt_in`).
- `bookings` & `booking_items`: Extensible booking record (event date snapshot + nullable stay/slot fields), server-computed subtotal/platform fee/GST/total, organizer commission snapshot, UTM attribution, reservation expiry, notification statuses.
- `payments` & `payment_webhook_logs`: Separate payment transaction records with gateway order/payment IDs, HMAC verification timestamp, and idempotency keys.
- `tickets`: Unique `ticket_code`, HMAC-SHA256 `signed_token` (`FW1.<nonce>.<sig>`), `qr_payload` (no PII), status (`ISSUED`, `CHECKED_IN`, `CANCELLED`, `REFUNDED`, `VOID`).
- `refunds`: Role-restricted refund records linked to booking & payment.
- `check_ins`: Authenticated gate scan audit trail (`CHECKED_IN`, `ALREADY_USED`, `INVALID_TOKEN`, `REVOKED_OR_VOID`).
- `policy_documents`, `audit_logs`, `analytics_events`, `admin_users`.

## 2. Key Endpoints

- `GET /api/tickets/{ticketCode}/qr.svg` — Returns QR SVG for opaque signed ticket token.
- `GET /api/tickets/{bookingReference}/pdf` — Streams OpenPDF digital ticket document.
- `POST /api/payments/verify` — Server-side HMAC-SHA256 signature verification & ticket issuance.
- `POST /api/payments/fail` — Releases reserved inventory on payment failure/cancellation.
- `POST /api/webhooks/payment` — Idempotent payment webhook endpoint (`X-FunWindo-Signature`, `X-Idempotency-Key`).
- `POST /api/analytics/track` — Funnel event tracking without sensitive customer data.
- `GET /admin/reports/export.csv` — Event-wise GMV, commission, gateway charge, refund & net payable CSV export.

## 3. Production PostgreSQL & Backup Notes

1. Set environment variables: `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD`, `FUNWINDO_GATEWAY_KEY_ID`, `FUNWINDO_GATEWAY_KEY_SECRET`, `FUNWINDO_WEBHOOK_SECRET`, `FUNWINDO_QR_SIGNING_SECRET`.
2. Run with `--spring.profiles.active=prod`.
3. Schedule automated daily `pg_dump` backups and test periodic restore drills before launch.
