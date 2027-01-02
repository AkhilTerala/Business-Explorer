# EB engineering design

**Session 8.3 · Discovery reads (Q03).** PostgreSQL builds the prefix query once and materializes matching IDs, locality IDs, publication times and priorities once per request. The locality totals and the selected keyset page read that same set. A union returns one row per enabled area plus at most the requested limit and one extra listing key. This keeps zero counts and empty pages independent. The service validates requested areas, sums their counts, signs the next cursor and loads the public listings in one batch under repeatable read. The public view still checks expiry at the time of that second statement.

The intermediate rows cost memory proportional to the number of matches. Check for temporary file spills at larger volumes. The existing publication index can select active candidates, while business and locality text comes from joins. An index on opportunity text alone cannot cover that combined search document.

**Q03 workload.** The benchmark extends the local samples to 200 businesses, 300 live listings, 900 expired listings and 2,000 seeker profiles. Twenty separate clients complete local sign-in before measurement. After a warm-up, each client starts at a different point in the same five-request cycle and issues the next request as soon as the previous one finishes. The cycle covers the newest page, ranked prefix search for `baris`, KPHB jobs, a detail read and a save or removal. The first three request six results. Clients alternate saving and removing their own bookmark. The write figure covers only those operations.

The driver times HTTP through body parsing and checks, records errors including 12-second timeouts, and includes failed attempts in the nearest-rank percentiles. It stops starting requests after 600 seconds, then drains in-flight work. The full-run flag requires zero errors and the [Q03 latency budgets](product.md). The API, PostgreSQL on temporary memory-backed storage and the load generator share a machine. The workload excludes startup, sign-in, browser rendering, external services and mobile network latency. Repeated sample text limits what this can tell us about real search distributions.

**Measurement on 22 December 2026.** The [ten-minute run](https://github.com/AkhilTerala/Business-Explorer/actions/runs/51081987553) on commit `87cdaa6` met both proposed budgets on a GitHub runner with four CPUs and 15 GiB RAM (AMD EPYC 7763, Ubuntu 26.04, Temurin 21, Node 24 and PostgreSQL 17). The run completed 207,065 reads and 51,767 writes. Ranked search had the highest individual read p95 at 121.05 ms. This synthetic run does not establish capacity on pilot hardware.

The two short diagnostics used the same two-CPU, 8 GiB Linux workspace (AMD EPYC 7763, Corretto 21 with tiered compilation limited to level 1, Node 24 and PostgreSQL 17). Both missed the budgets. Throughput rose slightly while p95 and timeouts worsened. The short runs cannot establish an end-to-end speedup.

| Run | Requests | Errors | Requests/s | Read p95 | Save/remove p95 |
| --- | ---: | ---: | ---: | ---: | ---: |
| GitHub, 600 s after | 258,832 | 0 (0%) | 431.35 | 101.38 ms | 48.68 ms |
| Workspace, 90 s before | 510 | 2 (0.39%) | 5.56 | 9,920 ms | 6,372 ms |
| Workspace, 90 s after | 566 | 8 (1.41%) | 5.91 | 10,109 ms | 7,273 ms |

For the ranked `baris` first page, `EXPLAIN (ANALYZE, BUFFERS)` on the same synthetic database showed two bitmap scans on `opportunity_due` before, each yielding 300 candidates. Each query rejected 250 rows during the join. Afterward, one bitmap scan and join produced 50 matching keys. Two CTE scans read those keys for grouping and the top seven rows. The warm plans touched 55 + 54 shared buffers before and 55 after, with zero temporary blocks written. SQL timing on the workspace varied widely. Check both plans and endpoint latency again as the catalogue grows.

**Session 8.2 · Concurrent changes (Q02).** Publication and suspension both lock the business first. If suspension wins, the reviewer must wait for verification. If publication wins, suspension immediately hides the listing while retaining the decision. Publication captures approved terms by joining the review to the live public view. Losing eligibility at that statement rolls back the status change and leaves the review open. Submission also checks the live view after waiting for locks. An audit failure rolls back the application, event and notification together.

A read-only application receipt uses PostgreSQL repeatable read to keep its version, status history, contact flags and outcome consistent across queries. Phone disclosure still checks permission in a separate locking transaction. The receipt conveys no enduring right to read a phone number.

**Interrupted application changes (Q08).** On a network failure, unreadable success response, HTTP 408, 5xx or 412, the receipt discards its displayed state and makes a single authenticated GET. A failed lookup can be retried manually. The browser never replays the write or infers which actor made a change. The receipt contains permission flags only. Viewing a phone number still takes a separate explicit action.

**Session 8.1 · Browser privacy (Q01).** The React build includes a Content Security Policy before loading assets. Only same-origin scripts, styles, fonts, images and requests are allowed. Inline scripts and plugins are blocked. The development server keeps React refresh available. Both Vite modes send frame, referrer, MIME and permissions headers. API responses use a separate sandbox policy because Spring serves data and private downloads.

For a deployment, serve the built files and `/api` over HTTPS on the same origin. The static host must send the headers in [the Vite configuration](../apps/web/vite.config.ts), including `Content-Security-Policy: frame-ancestors 'none'`. A meta tag cannot enforce framing rules. Preserve Spring's headers on API responses. Confirm these headers at the public edge before a pilot. Vite preview only exercises the build locally.

**Session 8.1 · Database isolation (Q01, Q06).** A Spring Boot Flyway migration strategy checks the active profile and effective migration locations before calling migrate. An unused schema can start in either mode. The existing repeatable sample scripts identify a local schema in Flyway history. Once versioned migrations have run without samples, the schema is reserved for non-local use. This check assumes intact history and separate databases. A partial initialization needs investigation before retrying. No schema change or conversion is involved.

**Session 7.3.** Bash entry points call the existing Node runtime to manage the local Spring JAR, Vite and Compose database. A private Unix socket in the checkout coordinates shutdown. Only the launcher owns its child processes. It stops PostgreSQL only if it started the service. Vite receives the API origin. Database credentials and the identity key stay out of the frontend environment. The local launcher's readiness check requests the locality catalogue directly and through Vite.

**Session 7.2.** Area counts and paging share one SQL filter definition over the public discovery view. A grouped left join retains enabled areas with zero matches. The service validates the requested set against this catalogue and sums selected counts. Counts are recalculated per request and can change as listings expire. One grouped result per page avoids an HTTP request for each locality. No device coordinates or spatial service are involved.

**Session 7.1.** Discovery uses PostgreSQL’s simple parser and three relevance groups. The read-only service fetches a bounded ordered key page, then loads the same public projection as detail in one batch under repeatable read. The signed cursor binds the rank group, timestamp, UUID, filters and order. A page can continue if its last listing disappears. The sample corpus supports regression tests only. Validate relevance with pilot users before adopting language-specific analysis or distance sorting.

**Session 6.3.** The admin access service checks a versioned non-staff account before each decision. Session verification serializes with access changes on the account row. See the [identity decision](decisions/001-local-identity.md) for sign-in and restoration rules. The audit read model includes only selected staff actions, with no general access to the underlying log.

**Session 6.2.** One transaction locks the report and, for enforcement, calls the existing listing or business service. The service locks the business before any listing, checks the target version and records the action before resolution. A stale target rolls back the entire operation. Suspension changes business standing while preserving listing statuses and application history. Existing access predicates immediately block discovery, applications and contact reveals.

**Session 6.1.** The admin module reads aggregate projections from PostgreSQL in a read-only repeatable-read transaction. The dashboard uses the same session, role gate and public eligibility view as existing flows. No analytics service, exports, contact data or evidence are involved.

## Session 5 · Applications and candidate tracking

The discovery module keeps saves private. The applications module locks the business, listing and then the application when present. After waiting for those locks, a new statement inserts from the live public projection and the matching published review. Each application keeps a copy of the name and skills shown in the preview. This avoids sharing future profile edits with previous recipients. The browser supplies the profile version it reviewed. Obvious contact patterns are omitted from shared text, but automated screening cannot detect every attempt to share private information. Only use fictional details in local testing.

The application version orders status events. The same transaction records an audit event and queues an in-app update for the other party. The inbox joins that event and rechecks membership when read. It does not contact a delivery provider. If submission returns an ambiguous result, the client checks the seeker’s receipt before allowing a retry. Local startup maps the original fictional listings to sample owner 97 and fictional review decisions by 98. No sample ownership or review is created outside the local profile.

**Session 5.3 · Phone disclosure.** Application decisions and permission changes share the application lock, but have independent version checks. A grant never travels with an application submission. The identity module authenticates and decrypts the verified phone only for a private self-preview or an authorized owner disclosure. The owner endpoint writes an audit record in the transaction before returning. In the demo all identities and phone numbers are synthetic. Approval of notice wording, retention and support procedures remains a launch gate.

**Session 5.4 · Outcome confirmation.** The same participant lock serializes confirmations for an accepted application. A unique party and actor constraint protects both sides, including when two owners respond for one business. The first attestation per party is permanent. The confirmed outcome view derives its timestamp from the second attestation. This keeps counting independent of closure, status refreshes and request retries.

## Session 4 · Opportunity management

The opportunities module writes through Spring transactions and JDBC to the same typed tables read by discovery. Owners lock their business before locking a listing. The server chooses a category-specific detail record and validates the supplied terms. The client sends rupee inputs as integer paise and converts the closing day to 23:59:59 in Asia/Kolkata. Public discovery retains a separate field allowlist and visibility predicate.

## Session 3 · Business ownership and review

The businesses module creates membership and the owner role in the registration transaction. It authorizes by active membership. The verification module owns private samples, request snapshots and independent decisions. Spring Security restricts review routes to the server-assigned admin role. Local startup grants this role to the shared synthetic suffix 98 and records the grant. No public request can grant reviewer rights.

Both services use Spring transactions and JDBC for explicit PostgreSQL locks, membership-scoped queries and audit writes. Writers lock the business before touching a case and read its current state again after acquiring the lock. The client also supplies a version precondition to avoid acting on a stale screen. The original discovery projection enforces current standing on every public request.

The local-only `EvidenceStore` adapter uses a private database table for tiny generated samples. This keeps sample bytes and metadata in a single transaction, including rollback. The server compares the complete payload with the expected sample before storing it and checks the digest on read. No real files, object-storage credentials, remote scanner or provider are configured. Production collection still requires an approved evidence policy, private storage, content inspection and retention controls.

## Session 2 · Identity

The identity module owns sessions, code verification, encrypted contact, roles and profile changes. Spring Security loads a principal from PostgreSQL on each request and checks the synchronizer token on unsafe methods. The servlet layer remains stateless to avoid a second cookie. The application creates a guest session through GET /session. Each sign-in rotates the opaque cookie and CSRF token. Only a digest of the cookie is stored. A guest session expires after 30 minutes and a signed-in session after 12 hours. The API sets no-store. The client keeps the token in memory, reloads the session on restored pages and signals sign-in changes across tabs without sharing credentials.

Spring Data JPA maps the account and seeker profile as one versioned aggregate. JDBC handles row locks, advisory locks, session reads and conditional challenge writes within Spring transactions on the same database. The explicit SQL keeps verification and account creation atomic without introducing a second service. Error handling is shared by discovery and identity. See the [local identity decision](decisions/001-local-identity.md).

## Implemented boundary · Session 1

Engineering selection on 18 December 2026 for the founder-requested discovery session. The deployable is a Java 21 modular monolith using Spring Boot 4.1.4, Maven 3.9.11 and PostgreSQL 17. The client uses Node 24, React 19.3.1, React Router 7.18.8, TypeScript 6.0.3 and Vite 8.4.4. See the POM and npm lockfile for resolved dependencies. The public HTTP contract is [OpenAPI 3.1](openapi.yaml).

The discovery controller binds and validates typed request records. The service checks filter combinations, handles cursors and returns explicit DTOs. Spring Data JPA maps a read-only view so lists and details share the visibility rule. The view joins standing and typed terms on every request. The same DTO on cards and details trades a larger response for one reviewed field allowlist. Server-generated cursor keys are process-local for this single instance. Rotation or restart requires a fresh first page. Revisit key distribution before scaling.

React Router owns committed search state. Native forms, local component state and abortable fetches handle transient state. Bundle fonts locally for the bilingual client. Session 1 restricted access to four public reads. Session 2 extends those routes with identity and profile endpoints. Static asset caching, installability, provider adapters and private modules remain future work.

## Broader foundation proposal

**Foundation draft for founder review.** React, TypeScript, Java, Spring Boot and PostgreSQL are the requested stack. The deployment boundaries, module interfaces and folder names below are proposals. The first release candidate should demonstrate one verified business publishing a job and a seeker finding and applying for it. Partnership and franchise listings use the same business identity and publishing workflow.

## High-level design

```mermaid
flowchart LR
  User["Seeker, owner or reviewer"] --> UI["React + TypeScript PWA"]
  UI -->|"Same-origin HTTPS /api/v1"| API["Spring Boot modular monolith"]
  API --> DB[("PostgreSQL")]
  API -->|"Authorized evidence access"| Store[("Private object store")]
  API --> OTP["OTP provider adapter"]
  DB -->|"Pending delivery records"| Worker["Scheduled work in Spring Boot"]
  Worker --> Notify["Notification provider adapter"]
  Worker --> DB
```

Serve the static mobile-first web client and route the API under one origin. The UI can use the user's chosen Telugu or English labels while showing an owner's listing in its original language. Cache versioned static assets in the service worker. Authenticated responses and evidence use private, no-store responses. Show an offline state and require reconnection to submit an application, preventing a stale cache from implying a successful submission.

One Spring Boot deployable owns request handling, scheduled work and provider adapters. Spring Security manages the server-side session, CSRF checks and route-level access. Application services check ownership and consent for the specific record. PostgreSQL handles transactions, text search, locality filters and aggregate counts. A private object store holds evidence bytes. PostgreSQL holds opaque storage references, access metadata and review decisions. Keeping the application and listing lifecycle in one database lets an apply request check eligibility and persist the application atomically. List, apply and report can still succeed during a notification provider outage.

**Scaling decisions.** Start with indexed locality and type filters for one Hyderabad cluster. Compare actual Telugu and English discovery queries with user expectations before adding language-specific analyzers. Consider PostGIS once callers need measured radius or distance sorting. Inspect slow query plans and load-test representative data before adopting a dedicated search service. Queue-backed services and separate deployables add failure boundaries that would need a measured benefit.

## Module ownership and low-level interfaces

| Java module | Records and responsibility | Interfaces used by other modules |
| --- | --- | --- |
| Identity | Accounts, roles, sessions, seeker preferences and private contact | Resolve current actor, obtain a public-safe seeker summary or authorized contact |
| Businesses | Profiles, locality, ownership and current business standing | Assert ownership, lock business for a standing-sensitive command, read public profile |
| Verification | Evidence metadata, private storage adapter, review requests and reviewer decisions | Record review and update business standing through the business module within one transaction |
| Opportunities | Listing lifecycle, shared fields, typed job/partnership/franchise terms, listing review | Submit, decide, close, read visible listing, check eligibility to apply |
| Discovery | Public search projections and seeker saves | Page eligible listings and read public profile summaries. Saved references also use current visibility rules |
| Applications | Applicant pipeline, per-application contact permission and two-party outcome confirmations | Apply, change status, grant/revoke contact access, record actual outcome |
| Trust and operations | Reports, moderation cases, audit history and operational metrics | Record report, invoke owning module's moderation command, append actor/action/target/time |
| Notifications | Delivery records, templates and delivery attempts | Enqueue within the command transaction and dispatch after commit |

Organize Java code by feature. Controllers parse DTOs and call application services. Each mutating service authorizes the actor for the particular record, acquires locks in a consistent order, validates the transition, writes state and the audit event, and returns a response DTO. Repositories scope queries by applicant ID or owned business where applicable. Role checks alone would give one owner access to another owner's applicants. The discovery projection can read multiple tables through a read-only query, using a public field allowlist shared by search and detail.

Use an enum-discriminated TypeScript union and matching Java DTO variants for `JOB`, `PARTNERSHIP` and `FRANCHISE`. Each variant has a dedicated validator. A job requires compensation and pay period, a partnership records role, capital expectations and proposed terms, and a franchise records investment range and authorization details. Reject contradictory payloads such as a job with a required investment. Moderation checks free text for deceptive or prohibited terms and exposed contact details. A reviewer uses evidence and judgment before approving. Persist monetary amounts in integer INR paise and API timestamps as UTC instants. The client formats amounts and dates for the pilot locale.

### First vertical slice

| Step | Command or query | Transaction and observable result |
| --- | --- | --- |
| 1 | Owner creates business profile and requests verification | Tie the business to its owner. Accept evidence for that business and link its cleared evidence IDs to the review request. Only eligible reviewers can access its contents. |
| 2 | Admin reviews the evidence | Check reviewer permissions and the request's current state. Persist the decision, reason and business standing together. Public output may expose a verification label. |
| 3 | Owner drafts a job and submits it | Validate job fields and future expiry. Move the draft to `PENDING` for explicit listing review. Return for changes takes it back to `DRAFT`. |
| 4 | Admin approves the job | Lock business then listing. Recheck verification, listing state, expiry and version before committing `PUBLISHED` and the publication time. |
| 5 | Seeker browses jobs in a locality | Match locality, type and optional search filters. Require verified business, published status and future expiry. Order newest first with UUID as a stable tie-breaker. |
| 6 | Signed-in seeker applies | Lock the same business and listing in that order. Recheck their eligibility using current time, validate the applicant, enforce one application per seeker/listing and commit `SUBMITTED`. The seeker can now track status. |

**Concurrency and retries.** Carry version tokens in ETags and require the client's last observed version on versioned updates. Two reviewers acting on a stale version cannot overwrite the winning decision. Uniqueness in PostgreSQL protects against simultaneous applications or saves. After a lost response the client can re-read its own record. Apply the same visibility predicate at search, detail and application time. A listing that expires between browsing and submitting yields an actionable unavailable response. The expiry worker updates persisted status in batches. Queries enforce the deadline even if the worker runs late. Suspending a business removes its listings from discovery through the same predicate. A listing removed by moderation is closed with a reason. Keep its application history available through authorized tracking views.

**Query path.** Normalize and parameterize search terms and cap the cursor page size. Filter by locality ID and opportunity type, then apply role-specific pay or investment filters using the typed detail table. For keyword searches the stored title and description vector is combined with public attributes at read time. The combined expression cannot use the title and description GIN index alone. Measure the filtered scan before adding a separate indexed projection. Compare wages within the requested pay period and use range overlap for investment. Join business standing at query time so owners' suspensions take effect on the next read. Seek past the last page's publication time and ID to avoid shifting offset pages during writes.

**Consent and outcomes.** Applying records interest. Contact access is a separate explicit grant from the seeker for that application. Each reveal goes through a fresh ownership, standing, grant and application eligibility check and records an access event. Revoking permission prevents subsequent reveals. The interface explains that an owner may already have seen the number. No private contact appears in applicant lists, public search, logs, analytics or notification text. After acceptance, store seeker and owner confirmations independently with a unique key per application and party. In one transaction serialize confirmation updates per application and recognize the first instant both affirm an actual start or deal. Count the application once in the reporting month for that instant. Acceptance alone contributes to pipeline metrics.

**Delivery and evidence failures.** Save status changes and pending notification delivery together. A scheduled dispatcher claims pending rows, retries transient errors with backoff and exposes exhausted deliveries to operations. Use a stable delivery key where providers support deduplication. Retrying a notification must never repeat a business command. For evidence, limit size and media types, validate file content, quarantine until cleared and check the current reviewer's access at read time. On failed metadata persistence, remove orphaned uploads using a bounded cleanup job. Track access and deletion without copying document contents into audit logs. Specify retention, deletion and legal exceptions before any collection of real evidence.

## Proposed repository layout

The following paths describe the intended greenfield application. Create them as their first feature lands.

```text
Business-Explorer/
  docs/                              Product requirements, design, contracts, roadmap and decisions
  apps/
    web/
      src/
        app/                         Router, session bootstrap, locale selection
        features/                    Discovery, seeker tracking, owner workspace, admin review
        components/                  Shared accessible forms, cards and status views
        api/                         Typed client, CSRF handling, DTOs and HTTP errors
        locales/                     Telugu and English catalogues
      public/                        App icons, manifest and public assets
      tests/                         Component and journey coverage
    api/
      pom.xml                        Proposed Maven build and wrapper
      src/main/java/<base-package>/
        identity/  businesses/  verification/  opportunities/
        discovery/  applications/  trust/  notifications/
      src/main/resources/
        db/migration/                Ordered PostgreSQL migrations
        application.yml              Safe defaults and external configuration references
      src/test/                      Domain, authorization, integration and contract coverage
  infra/
    compose.yml                      Local PostgreSQL and optional private storage emulator
  .github/workflows/                 Build, migration, test and package checks
```

Each Java module starts with a controller, a use-case service, domain types and persistence adapters as needed. Shared code stays small, for example currency conversion, the authenticated actor, the clock and problem responses. Keep generated API types aligned with the approved contract. Version the migration, API contract, UI states and relevant decision record in the same change as any user-visible behavior.

## Development and release boundaries

| Environment | Dependencies and evidence of readiness |
| --- | --- |
| Local development | React dev server proxies the API under the same origin. Run Spring Boot with a dedicated local profile and a real PostgreSQL database. Use synthetic businesses, seeded accounts, dummy evidence and test OTP and notification adapters. Display local delivery in a test-only sink accessible to developers. |
| CI | Pin supported toolchains and dependencies at implementation start. Build the web and Java artifacts. Apply migrations to an empty database and test upgrades from the previous schema. Run module tests and integration tests against PostgreSQL. Exercise the job journey with a real browser and evaluate accessibility in both pilot languages. |
| Production candidate | Make startup fail if test adapters or default credentials are selected. Require TLS, rotated server-side sessions, HttpOnly and Secure cookies, CSRF checks, scoped reviewer roles, rate limits and scrubbed structured logs. Before pilot launch, test private storage policy, expiry, backup restoration for data and evidence, moderation, provider delivery and recovery from missed deliveries. Select providers and obtain legal and privacy review before collecting real data. |

Priority regression cases include simultaneous applications, suspension racing publication, contact access after revocation, attempts by another owner to read applicants, listing expiry at submit time and double confirmation of one match. Track search and apply latency, provider failures, moderation backlog and outcome completeness. Pin service and database clocks to UTC and use Asia/Kolkata for the pilot reporting month. Use opaque trace IDs to correlate actions. Hosting, versions, provider credentials, service levels and production data-retention periods require documented choices before launch.

See the contract and entity design for field constraints and HTTP-specific behavior. [API design](api.md) · [PostgreSQL design](data-model.md)

## Session 8.5 · Local backup and recovery

The current local evidence adapter keeps bytes in PostgreSQL. A custom-format pg_dump therefore captures records and evidence in the same consistent snapshot. The backup command creates a new private directory and publishes its manifest only after the dump completes. The manifest records format, timestamps, size and SHA-256. The checksum detects accidental corruption. It does not authenticate an archive. Restore only backups from a trusted source.

The check command verifies the manifest and restores all schemas and data with pg_restore in one transaction. It creates its own PostgreSQL 17 container with temporary storage, no network and no published ports. It never accepts an existing restore target. Foreign keys and other restored constraints must succeed. Cleared evidence must have bytes matching its stored length and digest. Purged evidence must have no bytes. The result reports per-table counts, backup age and elapsed restore/check time. The temporary container and storage are removed after success or failure.

The archive includes private database records and sessions. Directory and file permissions restrict local access. Archives are unencrypted. Keep them in protected storage with a separate secure copy of the original identity key and configuration. Do not commit, publish or attach backups to CI reports. The tool never copies keys into the archive. Losing the identity key still prevents contact recovery. A failed backup directory is left for private inspection and cannot be reused as a destination.

These commands can be invoked by a scheduler and propagate failure through their exit status. Scheduling, off-device encrypted storage, retention, monitoring and a production object-storage adapter remain deployment decisions. No scheduler or paid storage is configured. A real pilot recovery exercise must include application startup with the original key, sign-in, evidence access, provider configuration and service cutover. The measured database drill does not establish the proposed 24-hour RPO, four-hour RTO or 99.5% availability target.

## Session 8.6 · Application recovery rehearsal

The independent `infra/recovery-app.mjs` drill tests a packaged API against a restored PostgreSQL snapshot. It first creates a fictional owner, profile, saved listing, business and submitted sample evidence through HTTP. It stops the source API before backing up, then removes the source database before restoring. Starting the API on the restored copy exercises Flyway validation, JPA schema validation and the original identity key. Subsequent HTTP checks compare the account identifier, profile, saved listing, pending review and exact evidence contents with the values captured before backup. A non-reviewer must receive 403 for private evidence. A new versioned profile write must succeed.

The generic database check retains its network-free default. Application drills explicitly request a password-protected, randomly assigned loopback database port. The API also binds only to loopback and chooses a free port. Configuration inherited from the caller is filtered, and a fresh identity key is retained only for the lifetime of the rehearsal. API output is used for startup detection without publishing logs or credentials. CI runs the drill after packaging the server. This verifies recovery with known synthetic data and a retained key. It does not test retrieval of a lost production key or production traffic cutover.

## Session 8.7 · Availability checks

The operations module exposes minimal liveness and readiness responses using Spring's existing application availability state and the JDBC data source. No additional monitoring service or dependency is introduced. Session resolution skips the two GET probes, preserving their independence from authentication storage. Hikari acquisition and validation have bounded waits. Database outages make readiness fail without making liveness fail.

The Node service checker calls both probes and public discovery through a supplied origin, accepts a valid empty listing page, and reports only status codes, check names, elapsed times and fixed failure categories. It never follows redirects or sends credentials. CI tests malformed responses and timeouts, runs the checker through the web proxy, and stops the recovery drill's temporary database to verify outage detection. A scheduler can store the JSON and alert on nonzero exit status. No monitoring host, scheduler, notification provider or monthly availability calculation is configured. The proposed Q05 availability target still requires continuous measurement, including application writes, in the deployed environment.

## Notification inbox product build

The header and inbox share a React notification provider backed by a private unread-count endpoint. The provider refreshes on navigation, after read actions, on reconnection or returning to the tab, and every minute while visible. Request sequencing and account identifiers prevent old responses from displaying a previous account's count. A failed count request hides the badge and shows an unavailable state in the inbox.

Unread filtering, counting and bulk marking use the notification repository's existing access predicate. Service methods retain transaction boundaries. V16 adds a partial index for unread records by recipient and cursor order. No delivery provider or background message service is introduced. Local verification for this build covers frontend compilation and API packaging with tests skipped. Dedicated notification integration and browser coverage remain outstanding.

## Business opportunity sections product build

The public business page uses three existing discovery reads, each scoped by `businessId` and `type` with a six-item first page. Each category uses its own server count and cursor, retaining public visibility rules and newest-first ordering. The combined count appears only after all three initial reads succeed. Sections load and recover independently. This adds two initial search requests compared with the previous mixed list and avoids adding another API contract or migration. Explore filters are preserved for navigation but do not restrict the business's sections.

Cards pass a return path through router state. The detail page accepts a business return path only when it points to its business profile; the Saved library continuation below adds the fixed /saved destination. A category fragment restores focus and scrolling after the profile sections finish loading. Returning reloads first pages instead of retaining previously expanded pages. Direct listing links retain the existing return to Explore. Frontend compilation and production bundling cover this build. New automated coverage and runtime verification remain deferred.

## Owner opportunity workspace product build

The existing owner listing endpoint accepts optional status and type filters and returns a dedicated page DTO with matching total and status counts. Ownership checks precede both page and count queries. Filter scope includes the actor, business, status and type. Existing unfiltered cursors remain compatible. Page filtering, counts and status projection share the same expiry expression, so expired published listings appear as EXPIRED before the worker catches up. Counts ignore the cursor and selected status while retaining the business and category. The existing business/creation-time index bounds these reads; this change adds no storage or migration. Rows and counts use separate statements, so concurrent changes can affect their respective results.

The owner UI stores filters and the current cursor in the route query. Filter changes reset the cursor. A listing detail link preserves that query for the return to Manage opportunities. Refresh reloads the first page without clearing filters. Existing guarded draft, publication and closure commands retain their behavior. Verification for this build is limited to frontend compilation and API packaging with tests skipped; dedicated automated and runtime checks remain deferred.

## Application tracking workspace product build

The existing seeker and per-listing owner endpoints return an application page DTO with a matching total and all five status counts. The application service checks ownership before reading the owner queue; page and count statements also retain their actor/ownership predicates. A repeatable-read transaction keeps both results on one data snapshot. Counts retain type and search while ignoring status and cursor. Query validation bounds search length, rejects control characters and normalizes surrounding whitespace. SQL parameters escape substring wildcard characters. Seeker search reads captured listing terms; owner search reads the shared applicant snapshot. No contact or private profile fields participate.

The existing seeker/submission and listing/status indexes bound the authorized rows and order. Literal substring matching scans that bounded set. No schema, external search provider or additional index is introduced. The React workspace keeps committed filters and the cursor in its route query, and receipts accept a return path only for the current participant's own application list or matching owner queue. Older status-only return state remains supported. Application decisions, contact consent and outcome confirmation retain their existing commands and guards. Build verification covers frontend compilation and API packaging with tests skipped; dedicated automated and runtime coverage remain deferred.

## Saved opportunity library product build

The saved-list endpoint joins each account's saved references to the existing public listing view for availability and type filtering. Page and count queries share the same predicates. Neither query reads hidden type or content from the opportunity table. A dedicated page DTO adds the total while preserving the existing item projection. The repeatable-read transaction batches public DTO loading and rechecks nullable projections against the requested filters; elapsed deadlines can still shorten a page. Cursors bind the account and all filters. The existing account/save-time index supports ordering, and no schema change is needed.

Library filters and the cursor live in the /saved route query. Listing cards carry the return destination in router state while using a clean public detail URL. The detail page accepts only the fixed /saved path or its own business profile as a contextual return. Older business return state remains supported. Refresh and acknowledged removal preserve filters and restart pagination. The implementation retains account-scoped reads, guarded idempotent writes and private unavailable placeholders. Build verification covers frontend compilation and API packaging; new automated coverage and runtime verification remain deferred.
