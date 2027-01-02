# Implementation roadmap

## Current session sequence · 18 December 2026

The founder’s session sequence brings guest discovery across all three types ahead of the first job posting. The original dependency plan below remains the reference for the complete pilot and launch gates. This change authorizes synthetic reads and leaves operating policy, outreach and production approval open.

1. **Public discovery** covers the read side of F05–F06 with synthetic supply and basic keyword and locality filters. See the [run and verification instructions](../README.md#run-locally).
2. **Authentication and user management** covers F01 for synthetic local identities with server-assigned roles, session security and private profiles. Real delivery remains a pilot dependency.
3. **Business onboarding and verification** covers F02–F03 with active ownership, generated evidence, independent review, correction history and publication gates. Real evidence and operational policy remain pilot dependencies.
4. **Opportunity management** starts with private, typed drafts and edit previews in 4.1. 4.2 adds review and publication. 4.3 adds reasoned owner and moderator closure, plus scheduled expiry.
5. **Applications and candidate tracking** covers F07–F10 and the participant side of F12. 5.1 adds private saves. 5.2 adds application receipts, candidate queues, decisions, withdrawals and in-app updates. 5.3 adds revocable phone sharing. 5.4 adds independent outcome confirmation. Administrative reporting follows in Session 6.
6. Administration covers moderation queues, reports, enforcement and metrics. 6.1 connects the independent review queues and the monthly outcome dashboard. 6.2 adds private reporting, adjudication, closure and business suspension. 6.3 adds staff decision history and versioned account suspension and restoration.
7. **Search and location** adds public-field prefix matching and optional relevance order in 7.1. 7.2 adds multi-locality discovery and matching counts. 7.3 adds persistent local settings and one-command startup and shutdown. Evaluate ranking and spatial needs with pilot participants once available.
8. Release checks cover security, resilience, accessibility and deployment readiness. 8.1 separates demo and non-demo databases before migrations and tests browser policies on the API and built client. 8.2 covers concurrent decisions, expiry during a write, atomic rollback and recovery after an interrupted application change. 8.3 shares discovery matching work and measures the Q03 workload against disposable pilot data. 8.4 checks mobile reflow and accessible keyboard navigation in English and Telugu. 8.5 adds local PostgreSQL backup, isolated restoration and evidence integrity checks. 8.6 verifies packaged API startup and authenticated reads and writes against restored synthetic data. 8.7 adds public health probes, discovery availability checks and a database outage rehearsal. 8.8 verifies interrupted submissions and receipt recovery, including HTTP timeouts and repeated read failures. Production scheduling, alerts, off-device storage and application cutover remain open. Each preceding session still requires tests.

**Product build continuation.** The notification inbox adds a header unread badge, unread filtering and bulk read actions to F12. Public business profiles now group jobs, partnerships and franchises with separate counts and pagination, category navigation and a return link from listing details. Compile checks accompany these builds. Dedicated notification and grouped-profile tests remain deferred at the founder's request.

The owner opportunity workspace adds server-side status/category filters, status counts, refresh and filter-preserving navigation to opportunity management. Frontend and API builds accompany the change. Dedicated workspace coverage and runtime checks remain deferred.

The saved opportunity library adds server-side category/availability filters, a matching total, saved dates and navigation back from listing details to F07. Unavailable entries remain private and removable. Frontend and API builds accompany the change; dedicated library coverage and runtime checks remain deferred.

The application tracking workspace extends F08–F09 with private participant search, seeker category filtering, status counts, refresh and receipt navigation that preserves filters and pagination. Frontend and API builds accompany the change; dedicated workspace coverage and runtime checks remain deferred.

Monetization remains contingent on validating the core marketplace.

Draft 0.1. Each engineering phase ends with a demonstrable user journey and evidence for its exit criteria. The 90-day figures in the PRD describe a business experiment. Engineering dates depend on staffing, validation and review.

## Discovery and founder review

| Workstream | Proposed owner and timebox | Evidence for the next decision |
|---|---|---|
| Market validation | Founder, first two weeks | Select a cluster and record 50 business and 100 seeker interviews as proposed in the brief. Count real needs by opportunity type, owners prepared to post clear terms, seeker interest by locality and manually confirmed outcomes. Record objections and actual follow-ups. |
| Pilot economics | Founder, during discovery and pilot | Document acquisition effort, moderation minutes per listing, cost per confirmed outcome and pricing responses. Record sample size and denominator. Compare actual spend with the agreed budget. |
| Product review | Founder, product and technical leads | Walk through one fictional cafe job, one working partnership with zero capital and one franchise requiring investment. Approve public fields, review powers, application transitions, consent language and the definition of a confirmed outcome. Record decisions in the project index. |

**Decision after discovery.** Review supply density, response delays, successful introductions and recurring objections. Write down the case for continuing, narrowing the segment or revising the proposition. Any thresholds for conversion or willingness to pay should be agreed before evaluating the experiment. The product can be reviewed and prototyped with synthetic data during discovery.

## Engineering backlog in dependency order

| Phase | Deliverable and dependencies | Demonstration and exit criteria |
|---|---|---|
| 0 · Foundation review | Current deliverable. Review the PRD, UI plan, state machines, schema and HTTP contract together. Settle decisions affecting the first slice and identify the operator who owns verification. | Walk a fictional business from pending to visible listing to application. Locate the enforcing rule in the API and data design at each step. Record founder decisions and unresolved launch gates. Implementation starts after foundation sign-off. |
| 1 · Verified local job | After foundation review, create the proposed monorepo, local PostgreSQL, synthetic fixtures and explicit development-only OTP, evidence-storage and notification adapters. Deliver sign-in, business creation, evidence review, one typed job draft, moderation, locality search, business detail and one tracked application. Scope F01–F06 and F08 to the happy path plus permissions. | On a clean machine execute documented startup, migrate an empty database and run CI. In separate guest, owner, reviewer and seeker sessions publish a fictional verified cafe job and apply. A pending business stays hidden, a second application returns the existing result or a documented duplicate error and an unrelated owner cannot read it. |
| 2 · Complete the job loop | Extend phase 1 with full job terms, preferences, saved listings, applicant management, contact consent/revocation, expiry, reports, notifications and outcome measurement. Cover F07–F13 for jobs and finish F01–F06 edge cases. | Show distinct first-party and second-party confirmations on an accepted application. Verify one counted outcome, zero for an acceptance alone, contact denial after revoke, an unavailable expired listing, a reasoned takedown and an audit record. Run concurrency tests against PostgreSQL. |
| 3 · Partnership and franchise discovery | Reuse phase 2 identity, ownership, lifecycle and review. Add the two typed forms, financial terms, appropriate filters, public authorization summary, review guidance and introduction-specific wording. | One verified business publishes all three types. Each validates only its own terms; localized screens distinguish periodic wages from proposed capital. A seeker can express interest separately in each listing. Public pages exclude evidence and private contact. Test both languages with target users. |
| 4 · Controlled pilot | Depends on phases 1–3, specialist legal/privacy review, an agreed evidence policy, staffing, provider and hosting decisions. Integrate production OTP, private evidence storage and selected delivery channels; implement observability, backup/restore and incident response. | Meet or explicitly revise and approve Q01–Q08 using measured evidence. Rehearse suspension, document access/deletion, provider failure, database restore and rollback. A real provider passes an authorized prelaunch integration check. Assign owners for reports and redress before admitting participants. |
| 5 · Learn and iterate | After pilot access is authorized, operate in the selected cluster; compare actuals with the pilot hypotheses. | Report cohort response times, match rates, confirmed livelihoods, repeat posting, paid tests and complaints. Make a documented expand/iterate/pause decision. Any paid promotion requires disclosed labeling and separate scope for payments, taxes and support. |

Stages describe dependencies. In particular the job slice is an internal demonstration; the planned three-category pilot includes phases 2–4. Offline writes, platform custody, guaranteed returns and automated recommendations are outside the release scope.

## Review and documentation during delivery

- Before each slice, agree on the requirement IDs, user-visible behavior and ownership of its data. Add a short architectural decision record under `docs/decisions/` when a durable choice changes dependencies, consent, state transitions or deployment.
- In the change implementing a slice, update the PRD, API examples, schema notes, UI states, migrations and relevant tests together. Link the change to the requirement and record any superseded decision with its rationale.
- Preserve representative fixtures for a job, partnership and franchise with fictional contact and evidence. Test both real PostgreSQL transactions and the full browser journey. Record measured performance, accessibility and restore results against the corresponding quality targets.
- Before each release, record a dated entry covering changes, migration/recovery steps, known issues, validation results and the person responsible. Maintain run instructions with the code as soon as a runnable slice exists.
