# FUNWINDO.COM — Luxury Is Finding You.

**Java Full-Stack Spring Boot 3.2.5 + Thymeleaf + Spring Security + JPA + OpenPDF Platform**  
Launch Focus: **Pune New Year Celebrations — 31 December 2026 (New Year 2027 Edition)**

---

## 1. Opening & Running in IntelliJ IDEA

1. Open **IntelliJ IDEA** -> **File -> Open** -> select `e:\funwindo`.
2. Ensure Project SDK is **Java 17** (already configured in `.idea/misc.xml` as `corretto-17`).
3. Let IntelliJ load the Maven project (`pom.xml`).
4. Click the green **Run** button next to the preconfigured **`FunWindoApplication`** run configuration (`.idea/runConfigurations/FunWindoApplication.run.xml`).
5. Open your browser at: **`http://localhost:8080`**

*(No external database setup is required for the client demo: an embedded H2 database is initialized automatically on startup in `./data/funwindo-db` with editable demo seed data. For PostgreSQL in production, activate `--spring.profiles.active=prod`.)*

---

## 2. Five Customer-Facing Pages

| Page | URL | Purpose |
|---|---|---|
| 1. Homepage | `http://localhost:8080/` | Hero campaign, New Year 2027 countdown, 4 event categories, featured events, Why FunWindo, FAQs |
| 2. Events Listing | `http://localhost:8080/new-year-pune` | Pune NYE events with Location, Event Type, Ticket Type, Price Range, Date & Sort filters |
| 3. Event Details | `http://localhost:8080/events/{event-slug}` | Direct Instagram/WhatsApp campaign landing page, ticket selector, venue map/rules/policies |
| 4. Booking & Payment | `http://localhost:8080/checkout` | Fast checkout, India mobile/email validation, server-side pricing, Razorpay/Cashfree Test Gateway |
| 5. Confirmation & QR | `http://localhost:8080/booking-confirmation/{ref}` | Verified booking confirmation, unique signed QR SVG per ticket, Download Ticket PDF, resend status |

---

## 3. Admin Panel & Gate Staff QR Scanner

Login at: **`http://localhost:8080/admin/login`**

| Role | Username | Password | Access |
|---|---|---|---|
| Super Admin | `superadmin` | `FunWindo@2027` | Full access to all modules |
| Event Manager | `eventmgr` | `Event@2027` | Categories, events, tickets, organizers, bookings, QR scanner |
| Finance | `finance` | `Finance@2027` | Payments, refunds, commission/settlement CSV reports |
| Support | `support` | `Support@2027` | Booking search & confirmation resend |
| Gate Staff | `gatestaff` | `Gate@2027` | Authenticated QR validation & manual booking lookup |

*Change all demo credentials and secrets (`FUNWINDO_GATEWAY_KEY_SECRET`, `FUNWINDO_WEBHOOK_SECRET`, `FUNWINDO_QR_SIGNING_SECRET`) via environment variables prior to production deployment.*

---

## 4. Database Schema, APIs & Handover Documentation

See [`docs/SCHEMA_AND_API.md`](docs/SCHEMA_AND_API.md) for entity schema, webhook/payment endpoints, and backup/deployment instructions.
