# College Complaint & Asset Management System

## DESCRIPTION

A real-world, deployment-ready College Complaint & Asset Management System built for
internship-level demonstration and suitable as a foundation for real college deployment.
Students and Faculty raise complaints about college facilities, equipment, labs, classrooms,
network, and other campus services; Department Coordinators manage their department's queue
against SLA commitments; Technicians / Lab Support work the complaints assigned to them; and
the College Administrator configures the system and manages college-wide data — all built on a
Spring Boot + MongoDB backend with a PrimeFaces (JSF) UI.

Every complaint is identified by a human-readable, globally unique **Complaint ID** in the format
`HD-YYYY-XXXXXX` (e.g. `HD-2026-000451`), which is the central reference connecting the student/
faculty member, department, equipment, category, priority, assignment, SLA state, comments,
history, notifications, and resolution for that complaint. The underlying identifier keeps its
original `HD-` prefix and generation mechanism for compatibility with every complaint already on
record — only the visible terminology changed from "Ticket ID" to "Complaint ID".

A complaint moves through a controlled lifecycle:

```
Created → Assigned → In Progress → Resolved → Student/Faculty Confirmation → Closed
```

with a controlled `Reopened` path back into active work if the student/faculty member finds the
issue isn't actually fixed, and terminal `Cancelled`/`Rejected` states for complaints a Department
Coordinator determines shouldn't proceed. Complete complaint history, notifications, SLA tracking,
and audit logs are retained for every complaint regardless of how it was resolved.

## FEATURES

- Student/Faculty complaint registration, with the complaint form's Student/Faculty name
  auto-populated and read-only (never a free-text field the caller can edit to impersonate someone
  else — identity always comes from the authenticated session server-side).
- Complaint tracking with a unique, human-readable Complaint ID connecting every piece of data
  about that complaint.
- Role-based portals for **Student/Faculty**, **Department Coordinator**, **Technician**, and
  **College Administrator**, each scoped to what that role is actually authorized to see (enforced
  server-side, not just hidden in the UI).
- Fully dynamic, college-configurable master data — Departments, Complaint Categories, Equipment
  Types, Locations, and SLA Rules are MongoDB-backed records the College Administrator creates/
  edits/deactivates through the UI, never hardcoded Java enums.
- Database-driven equipment selection: a student/faculty member picks equipment from real,
  registered records, never types an equipment ID by hand. Selecting an Equipment Type
  dynamically filters the Equipment dropdown to only matching, currently-eligible equipment.
- Complaint lifecycle: `NEW → ASSIGNED → IN_PROGRESS → (WAITING_FOR_USER) → RESOLVED → CLOSED`,
  with a controlled `REOPENED` path and terminal `CANCELLED`/`REJECTED` states.
- Department Coordinator complaint management: department-scoped queue, technician assignment,
  status/priority/category changes, internal staff notes, resolution.
- Technician assigned-complaint management: a Technician sees and can act only on complaints
  actually assigned to them — never another technician's queue, never department-wide access.
- SLA engine with response/resolution deadlines per priority, live status
  (`WITHIN_SLA`/`AT_RISK`/`BREACHED`/`COMPLETED_WITHIN_SLA`/`COMPLETED_AFTER_BREACH`), a background
  scheduler that proactively sweeps open complaints, and a two-level escalation (Department
  Coordinator → College Administrator) on breach.
- In-app notification center per role (complaint events, assignment, SLA warnings/breaches,
  escalation), with unread counts, mark-read/mark-all-read, and authorization-checked complaint
  navigation.
- Public comments (visible to Student/Faculty, Department Coordinator, Technician, and College
  Administrator) and Internal Staff Notes (support-only, never exposed to a Student/Faculty
  account, in either the comments view or the complaint history view).
- Resolution workflow: a Technician or Department Coordinator resolves with resolution details;
  the student/faculty member then either confirms (→ `CLOSED`) or reopens if the issue persists.
- College Administrator analytics dashboard and Reports page (status/priority/category/department
  distribution, SLA compliance %, resolution-time stats, technician workload, complaint-volume
  trends, date-range filtering, CSV export) — all backed by MongoDB aggregation, never
  `findAll()`+loop.
- Full complaint history and audit trail keyed by Complaint ID, plus a separate administrative
  audit log for non-complaint actions (master-data/user/config changes).
- Pagination throughout every list view (complaint queues, reports, audit log).
- Role-based authorization enforced by Spring Security's filter chain at the URL level, never by
  hiding menu items.
- BCrypt password hashing; password hashes are never returned in a response or logged.
- Server-side identity protection: no endpoint or JSF bean ever trusts a client-supplied user ID,
  role, or department ID — every identity check comes from `SecurityContextHolder`.
- Equipment/asset validation: the backend independently verifies a selected equipment record
  actually exists, is not retired/lost, and actually belongs to the equipment type submitted with
  it — a forged or mismatched combination is rejected outright, never silently corrected.
- Historical complaint traceability: a complaint keeps a denormalized snapshot of the department,
  category, equipment type, and other master-data names as they were at the time it was created,
  so it remains fully readable even after that master-data record is later renamed, deactivated,
  retired, or lost.

## ARCHITECTURE

```
Browser (JSF/PrimeFaces pages)
        │
        ▼
JSF Managed Beans (@Named, request-scoped)  ──CDI──▶  SpringServiceProducer  ──▶  Spring Services
        │                                                                              │
        ▼                                                                              ▼
Spring Security (role-based URL authorization)                              MongoDB Repositories
                                                                                        │
                                                                                        ▼
                                                                                     MongoDB
```

- **JSF beans never talk to MongoDB directly** — they call Spring `@Service` classes, which are the
  only layer that touches repositories and enforces business rules (ownership, department scope,
  technician-assignment scope, status-transition rules, SLA calculation).
- Spring-managed services/repositories are bridged into the JSF/Weld (CDI) world via
  `SpringServiceProducer`, since Weld cannot autowire `@Autowired` beans directly.
- A REST API (`/api/**`) exists in parallel for the Student/Faculty, Department Coordinator, and
  College Administrator operations, secured identically by `SecurityConfig`, primarily useful for
  testing/automation and as an integration surface.

## TECHNOLOGY STACK

| Layer | Technology |
|---|---|
| Language / Runtime | Java 21 |
| Framework | Spring Boot 4.1.1 |
| UI | JSF (Mojarra) + PrimeFaces 15, via JoinFaces |
| Security | Spring Security (form login, role-based authorization, BCrypt password hashing) |
| Database | MongoDB (Spring Data MongoDB) |
| Build | Maven (wrapper included — no local Maven install required) |
| Testing | JUnit 5, AssertJ, Spring Boot Test |

## USER ROLES

### Student / Faculty
- Raise complaints (equipment/category/department/location/priority, with equipment picked from
  a database-driven dropdown, never typed by hand).
- Track their own complaints — a paginated, filterable list of their own complaints only.
- Add public comments on their own complaints.
- View their own in-app notifications (complaint created/assigned/status-changed/resolved/
  reopened) — clicking a notification opens that complaint's details, still subject to ownership
  authorization.
- Confirm resolution (`RESOLVED` → `CLOSED`) or reopen a resolved/closed complaint if the issue
  persists.

### Department Coordinator
- View complaints within their own department only (resolved server-side from their own user
  record, never a client-supplied department ID).
- Assign/reassign a technician who belongs to the same department.
- Monitor complaint status, priority, and category, with changes constrained to an explicit
  allowed-transition map.
- Add public comments (visible to the student/faculty member) and internal staff notes (never
  visible to a Student/Faculty account).
- Monitor SLA — response/resolution deadlines and live SLA status per complaint, plus
  department-scoped analytics.
- Track department workload, including live SLA at-risk/breached counts.

### Technician / Lab Support
- View only complaints actually assigned to their own technician account — never another
  technician's queue, enforced server-side on every read and write, not just hidden in the UI.
- Search their own assigned complaints by Complaint ID, title, status, or priority — search
  results are always scoped to the authenticated technician; a complaint belonging to a different
  technician returns the same generic "not found" result as one that doesn't exist at all.
- View full complaint details for their own assigned complaints (student/faculty info, equipment,
  category, priority, description, SLA, history, comments, notes).
- Update complaint status within an intentionally narrow, allowed set:
  `ASSIGNED → IN_PROGRESS`, `IN_PROGRESS → WAITING_FOR_USER`, `WAITING_FOR_USER → IN_PROGRESS`.
  A Technician cannot cancel, reject, close, or reopen a complaint directly — those remain
  Department Coordinator / student-confirmation actions.
- Add public comments and internal staff notes on their own assigned complaints.
- Resolve complaints they're assigned to, with required resolution details.
- View SLA information (response/resolution deadlines, live status) for their assigned complaints
  — a Technician cannot modify SLA rules or configuration.
- Receive assignment notifications when a Department Coordinator assigns them a complaint, plus
  notifications for their own subsequent actions' downstream effects.

### College Administrator
- Manage user accounts (Student/Faculty, Department Coordinator, Technician, and other College
  Administrator accounts) — create, edit, activate/deactivate, reset passwords.
- Manage College Departments, Complaint Categories, Equipment Types, and Locations — the dynamic
  master-data pages: create, edit (in place — same record, no duplication), and deactivate.
- Manage Equipment/Assets — the college equipment inventory, with complaint-history traceability
  per piece of equipment.
- Manage SLA Rules (response/resolution time per priority).
- View system-wide complaints (no department restriction), with controlled cancellation.
- View Reports — filtered complaint-level export plus an analytics-summary export (department/
  category/priority/SLA/resolution/technician-workload), both downloadable as CSV.
- View Audit Logs — non-complaint administrative actions (user/master-data/config changes).
- Manage system settings and notifications.

## COMPLAINT WORKFLOW

```
Student/Faculty
    ↓
Raise Complaint
    ↓
Unique Complaint ID
    ↓
Department Coordinator
    ↓
Assign Technician
    ↓
Technician
    ↓
IN PROGRESS
    ↓
Resolution
    ↓
Student/Faculty Confirmation
    ↓
CLOSED
```

Every step along this path — creation, assignment, status changes, comments, internal notes,
resolution, confirmation, and reopening — is recorded in that complaint's own history, and
significant administrative actions are additionally captured in the system-wide audit log. Nothing
in this workflow deletes or overwrites a complaint's prior state; history only ever grows.

## TECHNICIAN WORKFLOW

- A Technician logs in through the same common login page as every other role
  (`/login.xhtml` → `POST /login`) — there is no separate technician-only login mechanism.
- On successful authentication, `RoleBasedAuthenticationSuccessHandler` redirects a
  `ROLE_TECHNICIAN` account to `/technician/dashboard.xhtml`.
- The Technician Dashboard shows only that technician's own assigned-complaint counts (total,
  new/assigned, in progress, waiting for student, resolved, closed, SLA at risk, SLA breached) —
  never system-wide or another technician's numbers.
- Every complaint a Technician can see or act on is filtered server-side by
  `assignedTechnicianId` matching their own resolved user ID — never a client-supplied ID. A
  Technician attempting to open another technician's complaint by guessing/editing its Complaint
  ID in the URL receives the same generic "not found" response as a nonexistent complaint.
- A Technician cannot reach `/admin/**` or `/supervisor/**` at all — enforced by Spring Security's
  URL-level role check, independent of anything the UI does or doesn't show.
- Within their own assigned complaints, a Technician can update status along the allowed
  transitions, add public comments, add internal staff notes, and resolve the complaint with
  resolution details — see the Technician role description above for the exact action set.
- Every Technician action — status change, comment, internal note, resolution — is recorded in
  that complaint's history (e.g. `TECHNICIAN_STATUS_CHANGED`, `COMMENT_ADDED`,
  `INTERNAL_NOTE_ADDED`, `TICKET_RESOLVED`), so a full trace of who did what and when is always
  available to a Department Coordinator or College Administrator reviewing the complaint later.

## EQUIPMENT / ASSET MANAGEMENT

Equipment Types are dynamic, college-configurable master data — not a fixed Java enum. Examples
the College Administrator can define include:

```
Laptop
Desktop / Lab Computer
Printer
Projector
Smart Board
Wi-Fi Router
Network Switch
CCTV Camera
Biometric Device
UPS
```

New types appear immediately in the Raise Complaint form's Equipment Type dropdown — no code
change required.

**Database-driven selection:** a student/faculty member never types an equipment ID by hand.
Selecting an Equipment Type triggers a server-side lookup that narrows the Equipment dropdown to
only matching equipment:

```
Equipment Type
    ↓
Database lookup
    ↓
Matching eligible equipment
    ↓
Equipment dropdown
```

Per the current implementation, "eligible" means the equipment record's status is not `RETIRED`
and not `LOST` — every other status remains selectable for a new complaint. If no eligible
equipment exists for the selected type, the dropdown shows an explicit "No equipment available for
this equipment type" message rather than an empty, ambiguous list.

**Backend validation:** the server never trusts the browser's Equipment Type + Equipment
combination at face value. When a complaint is submitted, the backend independently verifies the
selected equipment record actually exists, is not retired/lost, and actually belongs to the
equipment type submitted alongside it — a forged or mismatched combination is rejected outright
with a clear validation error, never silently corrected to whichever value happens to be "more
right."

**Historical readability:** a complaint captures the equipment's type name and other identifying
details at the time it was raised. If that equipment is later retired, marked lost, or its type is
renamed, every complaint that already referenced it remains fully readable with the information as
it was when the complaint was created.

## COLLEGE DEPARTMENTS

Departments are dynamic, college-configurable master data managed by the College Administrator —
not hardcoded. Examples currently configured include:

```
CSE       — Computer Science and Engineering
ECE       — Electronics and Communication Engineering
EEE       — Electrical and Electronics Engineering
Mechanical Engineering
Civil Engineering
Administration
Library
Examination Cell
Security
```

The College Administrator can create, edit, and deactivate departments through the Admin UI at any
time; a deactivated department disappears from new-complaint dropdowns immediately but every
complaint that already referenced it keeps its own denormalized department name, so historical
complaints remain fully readable regardless of later department changes.

## SLA

SLA = **Service Level Agreement** — the expected response and resolution timeframe for a
complaint, based on its priority.

The system tracks, per complaint:

- **Response deadline** and **resolution deadline** — computed once from the complaint's actual
  creation time and the College Administrator-configured SLA rule for its priority (recomputed
  from the *original* creation time on a priority change, never granting back already-elapsed
  time).
- **SLA status** — `WITHIN_SLA`, `AT_RISK`, `BREACHED`, `COMPLETED_WITHIN_SLA`, or
  `COMPLETED_AFTER_BREACH`, calculated from real backend timestamps only.
- A background scheduler (`sla.scheduler.interval-ms`, default 60 seconds) sweeps every open
  complaint system-wide, flips it into `AT_RISK`/`BREACHED` as appropriate, and raises exactly one
  notification per state per complaint — never a duplicate on every scheduler tick.
- Each priority's response/resolution time (in minutes) is configured by the College Administrator
  through the SLA Rules admin page — this README does not hardcode specific durations since they
  are intentionally configurable, not fixed business rules.

## SECURITY

Role-protected URL paths, enforced by Spring Security's filter chain (never by hiding UI menu
items):

| Path | Required Role |
|---|---|
| `/user/**` | `ROLE_USER` (Student / Faculty) |
| `/supervisor/**` | `ROLE_SUPERVISOR` (Department Coordinator) |
| `/technician/**` | `ROLE_TECHNICIAN` (Technician / Lab Support) |
| `/admin/**` | `ROLE_ADMIN` (College Administrator) |

Additional security properties actually implemented in this codebase:

- Passwords are BCrypt-hashed; the hash is never returned in any response or logged.
- Every identity check comes from `SecurityContextHolder`/Spring Security — no endpoint or JSF
  bean trusts a client-supplied user ID, role, or department ID.
- Department Coordinator access is scoped to their own department, resolved from their own user
  record server-side on every read and write — never a client-supplied department ID.
- Technician ownership isolation: a Technician can only read/act on complaints where
  `assignedTechnicianId` matches their own resolved user ID, re-checked on every request; a
  complaint belonging to a different technician (or department, for a Coordinator, or a different
  student/faculty member, for a User) returns the same generic "not found" response as a
  nonexistent complaint, so a client can't distinguish the two.
- Internal staff notes are never exposed to a Student/Faculty account, in either the comments view
  or the complaint history view.
- Backend equipment validation: a submitted Equipment Type + Equipment combination is independently
  re-verified server-side (exists, not retired/lost, actually matches the submitted type) — never
  trusted from the browser alone.
- `spring.web.error.include-stacktrace=never` / `include-message=never` — clients never see stack
  traces or internal exception detail; technical detail goes to the server log only.

## DATABASE

MongoDB, database name via `MONGODB_URI` (default `helpdesk_db`). Key collections:

| Collection | Purpose |
|---|---|
| `users` | All roles (Student/Faculty, Department Coordinator, Technician, College Administrator) — one identity model, role-filtered |
| `tickets` | The core complaint entity; every other collection below references it by `ticketId` (the Complaint ID) |
| `ticket_history` | Full audit trail per complaint (status/assignment/priority/SLA/resolution events) |
| `comments` | Complaint comments; `internal` flag distinguishes support-only notes from student/faculty-visible ones |
| `notifications` | Per-user in-app notifications, keyed by `userId` + `ticketId` |
| `departments`, `categories`, `asset_types`, `locations`, `sla_rules` | Dynamic college master data |
| `assets` | College equipment inventory |
| `audit_logs` | Non-complaint administrative action trail |
| `counters` | Complaint ID sequence counters, one document per year |

Indexes of note: unique index on `tickets.ticketId`; compound indexes on `tickets.departmentId+
createdAt` and `tickets.createdAt+status` (support Department Coordinator-scoped and College
Administrator system-wide analytics respectively); index on `tickets.slaStatus` (kept fresh by the
SLA scheduler, so analytics can aggregate on it directly). Collection names themselves are
unchanged from the original schema — only the College Complaint & Asset Management System's
visible terminology changed, not the underlying MongoDB structure.

## DYNAMIC CONFIGURATION

Departments, Complaint Categories, Equipment Types, Locations, and SLA Rules are **not** Java
enums — they are MongoDB documents the College Administrator manages through the UI. Creating a
new Complaint Category requires zero code changes and appears in the Raise Complaint form
immediately. Deactivating a record removes it from new-complaint dropdowns but every complaint
that already referenced it keeps a denormalized name captured at the time it was used, so
historical complaints remain fully readable regardless of later master-data changes.

## NOTIFICATIONS

Centralized through a single `NotificationService`; nothing creates a `Notification` document
directly from a controller or JSF bean. Every notification carries the human-facing Complaint ID.
Recipients are resolved server-side (owning student/faculty member, assigned technician/
coordinator, department coordinators, or all College Administrators on escalation) — never from
client input. Unread counts, mark-read, and mark-all-read are all scoped to the authenticated
caller's own `userId`.

## ANALYTICS

College Administrator gets system-wide analytics; Department Coordinator gets the same shape
scoped to their own department (resolved server-side from their own user record, never a
client-supplied department ID); Student/Faculty gets only their own complaint counts and SLA
summary. Everything is computed via MongoDB aggregation pipelines with a date-range filter, never
by loading the full collection into the JVM.

## LOCAL SETUP

**Requirements:**
1. Java 21 (JDK)
2. Maven — not required to install separately; use the bundled wrapper (`./mvnw` / `mvnw.cmd`)
3. MongoDB running locally (default: `mongodb://localhost:27017`), or reachable via `MONGODB_URI`

**Steps:**
```bash
git clone <repository-url>
cd demo
./mvnw clean package
```

## ENVIRONMENT VARIABLES

| Variable | Purpose | Default |
|---|---|---|
| `MONGODB_URI` | Full MongoDB connection string (includes database name) | `mongodb://localhost:27017/helpdesk_db` |
| `SERVER_PORT` | HTTP port the application listens on | `8080` |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile(s) — use `dev` locally for seed data, `prod` in production | *(none)* |

No credentials or secrets are hardcoded anywhere in the codebase; production values are supplied
entirely through these environment variables (or your platform's equivalent secret mechanism).

## RUNNING THE APPLICATION

**Local development** (seeds sample college departments/categories/SLA rules/dev accounts — see
`DevReferenceDataSeeder`/`DevTestUserSeeder`, both gated to `@Profile("dev")` and never active
otherwise):
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

**Production-style run** (no dev seeders, `Production` JSF stage, quieter logging — see
`application-prod.properties`):
```bash
java -jar target/demo-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

Then visit `http://localhost:8080/login.xhtml`.

## TESTING

Automated test suite (`src/test/java`) — current verified result:

```
Tests run: 32
Failures: 0
Errors: 0
Skipped: 0
BUILD SUCCESS
```

Coverage includes, at minimum: Complaint ID format/uniqueness under repeated generation, complaint
creation and ownership enforcement, role-based URL authorization for every role including
Technician (exercised against the real embedded server — see `AuthorizationSecurityTest` and
`TechnicianAuthorizationTest`), Technician ownership isolation and assigned-complaint workflow
(`TechnicianTicketServiceTest`), SLA status calculation across every state, notification creation
and ownership enforcement, and dynamic master-data create/edit/deactivate (no duplication).

```bash
./mvnw clean test
```

Manual/exploratory testing performed during development additionally covered: 20-way concurrent
complaint creation (zero duplicate/gap/null IDs), full complaint lifecycle traceability across all
four roles, input validation (blank fields, invalid formats, oversized text, duplicate master-data
codes, negative SLA values), error handling (invalid status transitions, nonexistent complaints —
safe messages, no stack traces), equipment type/equipment mismatch rejection, retired/lost
equipment exclusion, and a full end-to-end scenario (department → coordinator → technician →
student/faculty → complaint → assignment → SLA → internal note → resolution → confirmation →
admin trace).

## DEPLOYMENT

See the **Backup & Recovery Recommendations** below for operational notes. In short:
```bash
./mvnw clean package
java -jar target/demo-0.0.1-SNAPSHOT.jar \
  --spring.profiles.active=prod \
  --MONGODB_URI=<your-mongodb-uri>
```
The packaged jar is self-contained (embedded Tomcat) and requires only a reachable MongoDB
instance and the environment variables above.

### Initial Admin Setup

There is no hardcoded production College Administrator account. In a fresh (non-`dev`)
environment, create the first Administrator account directly in MongoDB against the `users`
collection with a BCrypt-hashed password (e.g. using `BCryptPasswordEncoder` from a short one-off
script, or temporarily enabling the `dev` profile in a controlled environment to seed one and then
rotating its password immediately) — the Admin UI can create every subsequent account once one
Administrator exists.

### Backup & Recovery Recommendations

- Use `mongodump`/`mongorestore` (or your MongoDB provider's managed backup/point-in-time-restore
  feature) on a regular schedule appropriate to your complaint volume; `ticket_history`,
  `audit_logs`, and `notifications` grow continuously and are never pruned automatically by this
  application — retention/archival policy is an operational decision for the deploying college,
  not something this codebase enforces or should silently do.
- Do not run destructive cleanup jobs against production data; this application performs no
  automatic deletion of complaints, history, or audit records by design.
- Restore into a separate/staging MongoDB instance first when practical, and verify `tickets.
  ticketId`'s unique index and the `counters` collection's per-year sequence are consistent with
  the restored complaint set before pointing the application at it.

## IMPORTANT DEVELOPMENT NOTES

- Master data (Departments/Complaint Categories/Equipment Types/Locations/SLA Rules) must remain
  dynamic, MongoDB-backed configuration — never reintroduce these as Java enums or hardcoded
  lists.
- Every complaint-related write must keep `Ticket.ticketId` (the Complaint ID) as the durable
  cross-reference; do not introduce a second identifier scheme for the same entity, and do not
  change its `HD-YYYY-XXXXXX` format without a full historical-compatibility review.
- Master-data edits update the existing record in place; they must never delete-and-recreate,
  which would break every historical complaint's reference.
- JSF beans that hand-construct a request DTO and call a service method directly bypass Spring
  MVC's `@Valid` (that annotation only fires for the REST controllers' `@RequestBody` path) — any
  DTO validation constraint that matters must also be checked explicitly in the service method
  itself, matching the pattern already used for complaint/comment/note/resolution length limits.
- Technician access must remain scoped strictly to `assignedTechnicianId` matching the
  authenticated technician's own resolved user ID — never widen this to department-wide or
  system-wide access without an explicit, deliberate design change.
