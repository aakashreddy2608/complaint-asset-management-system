# API Reference

REST endpoints backing the same operations as the JSF UI. All are secured identically to their
JSF counterparts by `SecurityConfig` (`/api/admin/**` → `ROLE_ADMIN`, `/api/supervisor/**` →
`ROLE_SUPERVISOR`, everything else under `/api/**` → any authenticated user, with per-ticket
ownership/department scope enforced in the service layer regardless of role). Authentication is
the same session-based form login used by the UI (`POST /login`); there is no separate token
scheme. No endpoint accepts `userId`, `role`, or `departmentId` as client input — identity and
scope always come from the authenticated session.

Error responses never include stack traces or internal exception detail
(`spring.web.error.include-stacktrace=never`, `include-message=never`); a validation or
authorization failure returns a safe, generic message.

## Authentication

| Method | Endpoint | Purpose | Authorization | Notes |
|---|---|---|---|---|
| POST | `/login` | Form-login processing URL (`username`, `password`) | Public | On success, redirects by role via `RoleBasedAuthenticationSuccessHandler` |
| GET | `/logout` | Ends the session | Authenticated | Invalidates session, clears `JSESSIONID` |

## Tickets (User-owned)

| Method | Endpoint | Purpose | Authorization |
|---|---|---|---|
| POST | `/api/tickets` | Create a ticket for the authenticated user | `ROLE_USER` |
| GET | `/api/tickets/my` | Paginated list of the caller's own tickets (`status` filter optional) | Owner only |
| GET | `/api/tickets/statistics` | Per-status ticket counts for the caller | Owner only |
| GET | `/api/tickets/{ticketId}` | Full details of one of the caller's own tickets | Owner only |
| GET | `/api/tickets/{ticketId}/history` | Ticket history (internal-note entries excluded) | Owner only |
| GET | `/api/tickets/{ticketId}/comments` | User-visible comments only | Owner only |
| POST | `/api/tickets/{ticketId}/comments` | Add a comment (always `internal=false`) | Owner only |
| POST | `/api/tickets/{ticketId}/confirm-resolution` | `RESOLVED` → `CLOSED` | Owner only, ticket must be `RESOLVED` |
| POST | `/api/tickets/{ticketId}/reopen` | `RESOLVED`/`CLOSED` → `REOPENED` | Owner only |

**Create ticket request:** `departmentId`, `categoryId`, `priority`, `title`, `description`
required; `assetId`/`assetTypeId`/`location`/`phone` optional. **Response:** `ticketId`, `status`,
`createdAt`, confirmation message.

## Tickets (Supervisor, department-scoped)

| Method | Endpoint | Purpose | Authorization |
|---|---|---|---|
| GET | `/api/supervisor/tickets/department` | Paginated department queue (`status` filter optional) | `ROLE_SUPERVISOR`, own department only |
| GET | `/api/supervisor/tickets/statistics` | Department ticket + live SLA at-risk/breached counts | Own department |
| GET | `/api/supervisor/tickets/technicians` | Active technicians in the caller's department | Own department |
| GET | `/api/supervisor/tickets/{ticketId}` | Ticket detail | Own department only |
| GET | `/api/supervisor/tickets/{ticketId}/history` | Full history (internal notes included) | Own department only |
| GET | `/api/supervisor/tickets/{ticketId}/comments` | User-visible comments | Own department only |
| GET | `/api/supervisor/tickets/{ticketId}/internal-notes` | Internal notes | Own department only |
| POST | `/api/supervisor/tickets/{ticketId}/internal-notes` | Add an internal note | Own department only |
| POST | `/api/supervisor/tickets/{ticketId}/assign` | Assign/reassign a technician (same department) | Own department only |
| POST | `/api/supervisor/tickets/{ticketId}/status` | Change status per the allowed-transition map | Own department only |
| POST | `/api/supervisor/tickets/{ticketId}/priority` | Change priority (recomputes SLA deadlines) | Own department only |
| POST | `/api/supervisor/tickets/{ticketId}/category` | Change category | Own department only |
| POST | `/api/supervisor/tickets/{ticketId}/resolve` | Resolve (from an actively-worked status) | Own department only |

A ticket outside the caller's department returns the same generic "not found" response as a
nonexistent ticket ID.

## Tickets (Admin, system-wide)

| Method | Endpoint | Purpose | Authorization |
|---|---|---|---|
| GET | `/api/admin/tickets` | System-wide search (ticketId/department/status/priority/category filters) | `ROLE_ADMIN` |
| GET | `/api/admin/tickets/{ticketId}` | Ticket detail, any department | `ROLE_ADMIN` |
| GET | `/api/admin/tickets/{ticketId}/history` | Full history | `ROLE_ADMIN` |
| GET | `/api/admin/tickets/{ticketId}/comments` \| `/internal-notes` | Comments / internal notes | `ROLE_ADMIN` |
| POST | `/api/admin/tickets/{ticketId}/cancel` | Controlled cancellation (never a hard delete) | `ROLE_ADMIN` |

## Admin — Users / Master Data / Assets / Audit

| Method | Endpoint | Purpose | Authorization |
|---|---|---|---|
| GET/POST | `/api/admin/users`, `/api/admin/users/{id}/update`, `/toggle-active`, `/reset-password` | User/Supervisor/Technician/Admin management | `ROLE_ADMIN` |
| GET/POST | `/api/admin/assets`, `/api/admin/assets/{id}/update`, `/status` | Asset inventory + ticket-history lookup (`/{id}/tickets`) | `ROLE_ADMIN` |
| GET | `/api/admin/audit` | Audit log, paginated, optional `entityType` filter | `ROLE_ADMIN` |

Departments/Categories/Asset Types/Locations/SLA Rules are managed through the corresponding JSF
pages (`/admin/departments.xhtml` etc.) rather than a separate REST surface; the underlying
`AdminMasterDataService` methods are the same ones a REST controller would call if one were added.

## Notifications

There is no dedicated REST controller for notifications — the notification center
(`/user/notifications.xhtml`, `/supervisor/notifications.xhtml`, `/admin/notifications.xhtml`) is
JSF-only, backed by `NotificationService`, always scoped to the authenticated caller's own
`userId`. Marking a notification read/all-read is likewise scoped server-side; a caller cannot
mark another user's notification read by supplying a different id.

## Reports

Reports (`/admin/reports.xhtml`) and their CSV exports are JSF-only (`AdminReportsBean`), reusing
`AdminTicketService.searchForExport` and `AnalyticsService`'s aggregations — no separate REST
endpoint exists for these; both CSV downloads are triggered via `p:fileDownload` from the Reports
page and respect whatever filters (date range, department, category, priority, status, SLA status)
are currently selected.
