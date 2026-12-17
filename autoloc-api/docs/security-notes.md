# AutoLoc — Spring Security Architecture Notes

This document summarizes the authentication and authorization setup in `fr.ece.autoloc.security.SecurityConfig` and `fr.ece.autoloc.web.controller.SecurityDemoController`.

---

## 1. Access Matrix

| Endpoint | Anonymous | `USER` (`student`) | `ADMIN` (`admin`) | `AGENT` / `MANAGER` |
|---|---|---|---|---|
| `GET /api/public/ping` | `200 OK` | `200 OK` | `200 OK` | `200 OK` |
| `GET /api/hello` | `401 Unauthorized` | `200 OK` | `200 OK` | `200 OK` |
| `GET /api/admin/report` | `401 Unauthorized` | `403 Forbidden` | `200 OK` | `403 Forbidden` |
| `GET /api/vehicules/**` | `401 Unauthorized` | `403 Forbidden` | `403 Forbidden` | `200 OK` |
| `POST/PUT/DELETE /api/vehicules/**` | `401 Unauthorized` | `403 Forbidden` | `403 Forbidden` | `AGENT`: `403`, `MANAGER`: `2xx` |
| `GET /actuator/health`, `/actuator/prometheus` | `200 OK` | `200 OK` | `200 OK` | `200 OK` |

---

## 2. Design Questions & Answers

### Why must `/api/admin/**` be declared before `/api/**`?
Spring Security evaluates `authorizeHttpRequests` rules **top-to-bottom on a first-match-wins basis**. If `.requestMatchers("/api/**").hasAnyRole("USER", "ADMIN", ...)` appeared before `.requestMatchers("/api/admin/**").hasRole("ADMIN")`, requests to `/api/admin/report` would match `/api/**` first and allow `USER` access, bypassing the `ADMIN` restriction. Placing `/actuator/health`, `/actuator/prometheus`, `/api/public/**`, and `/api/admin/**` before broader patterns guarantees strict least-privilege enforcement.

### What is the difference between `401 Unauthorized` and `403 Forbidden`?
- **`401 Unauthorized` (unauthenticated):** The client presented no credentials or invalid credentials (`Authorization: Basic ...` missing/incorrect). The server cannot verify identity.
- **`403 Forbidden` (unauthorized):** The client successfully authenticated (identity is known, e.g. `student` with `ROLE_USER`), but lacks the required authority (`ROLE_ADMIN`) for the requested resource.

### Why are passwords encoded with BCrypt instead of stored in plain text?
`BCryptPasswordEncoder` (strength 12) applies a per-password cryptographic random salt and an intentionally slow adaptive key-derivation work factor. Plain-text passwords expose credentials immediately on any memory dump, config leak, or database breach, and unsalted fast hashes (MD5/SHA-256) fall to rainbow tables and GPU cracking. BCrypt prevents precomputation attacks and makes brute-force guessing computationally expensive.

### Why are in-memory users suitable for this exercise but not production?
`InMemoryUserDetailsManager` keeps user definitions solely in JVM heap memory:
- Credentials are not persisted across restarts or shared across horizontally scaled instances.
- Users cannot self-register, rotate passwords, or be locked/revoked dynamically without redeploying or restarting.
- There is no audit trail, password expiration, MFA, or role management UI.
- In this repository, passwords are injected via environment variables (`AUTOLOC_USER_PASSWORD`, `AUTOLOC_ADMIN_PASSWORD`, `AUTOLOC_MANAGER_PASSWORD`, `AUTOLOC_AGENT_PASSWORD`) with random `SecureRandom` ephemeral generation when unset, ensuring no static passwords are committed to source control.

### What would be needed to load users and roles from MySQL?
1. **Schema & Entities:** Create a `UserAccount` (or `Employe` security extension) JPA entity stored in MySQL with `username`, `passwordHash` (`BCrypt`), `enabled` flag, and a `role` / `Set<Role>` association.
2. **Repository:** Add a `UserAccountRepository` (`findByUsername(String username)`).
3. **Custom `UserDetailsService`:** Implement `loadUserByUsername(String username)` to fetch the MySQL record, map database roles to `GrantedAuthority` (`ROLE_...`), and return Spring Security `UserDetails` (removing `InMemoryUserDetailsManager`).
4. **Password lifecycle:** Hash passwords with `PasswordEncoder` before persisting new users, and enforce password policy / account lockout rules.

---

## 3. Stateless HTTP Basic & CSRF Note

This service is configured as a stateless REST API (`SessionCreationPolicy.STATELESS`) authenticated per-request via HTTP Basic `Authorization` headers, with no browser session cookies. Disabling CSRF is safe under pure header-based authentication; if cookie-backed sessions or browser forms are added later, CSRF token protection must be re-enabled.
