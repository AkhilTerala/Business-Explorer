# PostgreSQL schema proposal

**Review draft · 18 November 2026.** The primary record is a business. A café can offer a daily-wage job and a working partnership from the same verified profile. Each offer has its own terms, review history, applications and expiry. The names below describe the proposed storage contract. Implementation and migrations follow foundation review.

## Relationships

```mermaid
erDiagram
    ACCOUNT ||--o{ BUSINESS_OWNER : owns
    BUSINESS ||--|{ BUSINESS_OWNER : has
    BUSINESS ||--o{ VERIFICATION_CASE : submits
    VERIFICATION_CASE ||--o{ CASE_EVIDENCE : cites
    BUSINESS ||--o{ OPPORTUNITY : publishes
    LOCALITY ||--o{ OPPORTUNITY : locates
    OPPORTUNITY ||--o| JOB_DETAIL : specifies
    OPPORTUNITY ||--o| PARTNERSHIP_DETAIL : specifies
    OPPORTUNITY ||--o| FRANCHISE_DETAIL : specifies
    OPPORTUNITY ||--o{ APPLICATION : receives
    ACCOUNT ||--o{ APPLICATION : submits
    ACCOUNT ||--o{ SAVED_OPPORTUNITY : saves
    OPPORTUNITY ||--o{ SAVED_OPPORTUNITY : is_saved
    APPLICATION ||--o{ CONTACT_CONSENT_EVENT : records
    APPLICATION ||--o{ OUTCOME_ATTESTATION : receives
```

### Storage conventions

Use PostgreSQL `uuid` surrogate primary keys and foreign keys of the same type. A column named `id` below is the primary key. Join tables identify their composite keys explicitly. Event times use `timestamptz`, ordered by time and ID. Store UTC instants and convert the pilot reporting window to Asia/Kolkata. Mutable aggregates carry `created_at`, `updated_at` and a monotonically increasing `version bigint`. Vocabulary fields use constrained text. Store user-authored Telugu and English as UTF-8. Budgets, pay and capital ranges are `bigint` in INR paise, with bounds of zero or greater, lower ≤ upper and equal endpoints for fixed amounts. Employment earnings always carry a pay period. Proposed business prices are experiments outside the listing schema.

## Relations and constraints

| Relation | Principal columns and rules |
| --- | --- |
| `account` | `id, status, preferred_language, display_name`. Constrain preferred language to `en` or `te`. Separate public business identity and private account identity. |
| `account_contact` | `account_id` PK/FK, unique keyed lookup digest of normalized verified phone, encrypted phone, key version, verified timestamp. Only the authentication and authorized contact paths need the clear number. |
| `account_role` | PK `(account_id, role)`. Account roles can coexist. Granting admin access requires an audited privileged operation. Per-business authority comes from membership. |
| `otp_challenge`, `session` | Bind a short-lived challenge to phone lookup digest, encrypted normalized destination, keyed code verifier, expiry, failed attempts and consumption time. Release the verified number to account creation only after successful verification and purge the challenge destination on completion or expiry. Store an opaque session identifier digest, optional account FK for anonymous sessions, CSRF binding, expiry and revocation time. Rotate the session identifier and CSRF token at sign-in. Limit attempts per challenge and destination. Consume a challenge atomically before creating a session. |
| `locality`, `seeker_profile` | Locality has `id, city, code, name_en, name_te, enabled` with unique `(city, code)`. Profile PK `account_id`, nullable locality FK, skills and interests as text arrays and optional private maximum one-time investment budget in paise. Canonical locality IDs support filtering across UI languages. |
| `business`, `business_owner` | Business has `id, name, sector, locality_id, description, status, version`. Status starts `PENDING`. Membership links `(business_id, account_id)` as PK, with grant and optional end time. Create the profile and first owner together. Require an active owner and prevent removing the last active owner from an operating business. |
| `verification_case` | `id, business_id, submitted_by, status, submitted_at, decided_by?, decided_at?, decision_reason?`. One pending submission per business via partial unique index. Resubmission creates a new case. A decision references the reviewing admin and the reviewed evidence. Business suspension, owner changes and verification decisions are audited separately. |
| `private_file`, `case_evidence` | File has `id, business_id, uploaded_by, object_key` (unique), declared and detected media types, size, integrity digest, upload/scan status, creation and purge times. Case/evidence link PK `(case_id, file_id)`. Include business FK on the link and composite FKs to enforce the same business on both sides. Keep blob bytes in private object storage. Retain a minimal metadata tombstone after blob erasure per policy. |
| `opportunity` | `id, business_id, type, content_language, title, description, locality_id, status, expires_at, published_at?, closed_at?, closure_reason?, version`. Common title/description hold author-supplied content in the declared language. A moderation decision records the exact submitted version. FK `business_id` is immutable following creation. |
| `job_detail` | `opportunity_id` PK/FK, `employment_kind` (`FULL_TIME`, `PART_TIME`, `DAILY_WAGE`), `pay_min_paise, pay_max_paise, pay_period, work_hours, skills text[]`. Require a complete pay range and explicit unit before submission. A daily-wage role's pay unit is shown in results. |
| `partnership_detail` | `opportunity_id` PK/FK, `role, capital_min_paise, capital_max_paise, ownership_terms, profit_terms`. A zero contribution can be stated explicitly. State the work expected and proposed ownership/profit arrangement in the reviewed text. |
| `franchise_detail` | `opportunity_id` PK/FK, `investment_min_paise, investment_max_paise, authorization_summary, authorization_file_id` (private FK). Require evidence from the same business and reviewer approval before publication. The summary is public. |
| `listing_review` | `id, opportunity_id, submitted_version, submitted_at, reviewer_id?, decided_at?, decision?, reason?`. A single open review per listing, plus unique `(opportunity_id, submitted_version)`. Return-to-draft reasons stay visible to the owner. Record a moderation closure reason when a published listing is removed. |
| `application` | `id, opportunity_id, seeker_id, approved_review_id, status, submitted_at, first_owner_response_at?, version`. Unique `(opportunity_id, seeker_id)` throughout the lifecycle, including withdrawal. Use a composite FK to the exact approved review and its listing. The owning business derives from the listing. |
| `application_status_event` | PK `(application_id, sequence)`, plus `old_status?, new_status, actor_id, recorded_at`. Append the initial submission and each authorized transition in the state-change transaction. The tracking view orders by sequence and presents only participant-visible fields. |
| `saved_opportunity` | PK `(account_id, opportunity_id)`, `saved_at`. Repeated save is idempotent. Closed or expired listings can appear as unavailable in the private saved list. |
| `contact_consent_event` | `id, application_id, seeker_id, action, notice_version, sequence, recorded_at`. Actions `GRANTED` and `REVOKED`. Unique `(application_id, sequence)`. Composite FK `(application_id, seeker_id)` points to the applicant. Serialize against the application row and append only when the grant state changes. The latest event controls access. Use the latest sequence (zero before any event) as the consent version and compare it under the same lock for grants and revocations. An empty history means consent has never been granted. |
| `outcome_attestation` | PK `(application_id, party)`. Fields `party` (`SEEKER` or `OWNER`), `actor_id, recorded_at`. Require an accepted application and authorize the actor for that party. Both attest to an actual start or concluded deal, using the listing type to identify the milestone. Unique `(application_id, actor_id)` also prevents the same person from filling both roles. |
| `report` | `id, reporter_id, opportunity_id?, business_id?, category, private_description, status, assigned_admin_id?, resolution?, resolved_at?`. Check exactly one target FK is populated. Restrict access to narratives. Resolution and any enforcement action share an audit correlation ID. |
| `notification` | `id, recipient_id, event_key, template_key, resource_id, created_at, read_at?, delivery_state`. Unique `(recipient_id, event_key, template_key)` prevents duplicate logical alerts. Store a resource reference and render allowed details on access. |
| `audit_event` | `id, actor_id?, action, subject_type, subject_id, from_status?, to_status?, reason_code?, request_id, occurred_at`. Write server-side in the same transaction as a protected operation. Restrict reads, deny application updates and deletes, and apply the approved retention policy through a dedicated process. Exclude OTPs, phone numbers, evidence bytes, signed URLs and free-text case narratives. |

**Typed details.** A listing has exactly one detail row matching its immutable `type`. Give the parent a unique `(id,type)` key. Each detail table carries a type constrained to its own constant and a composite FK to that parent. Create both rows in one transaction and use a deferred constraint trigger on parent/detail writes to verify presence at commit. Draft detail fields may be incomplete. The submit command validates all fields for the type, a future expiry and an active owner. The publish command rechecks the current business and the version under review.

## Writes and reads that must agree

| Event | Transactional rule | Acceptance example |
| --- | --- | --- |
| Review a business | Lock business then the pending case. Require a reviewer independent of the business. Approve/reject only once and record the decision, business state and audit event together. A suspended business requires explicit admin action before reuse. | Two admins act on one pending case. Only the first decision commits. |
| Publish or suspend | Public discovery, detail and apply all require `business.status = VERIFIED`, `opportunity.status = PUBLISHED` and `expires_at > statement_timestamp()`. Lock the business before affected listings for mutations. Suspension blocks public visibility and new applications through the business standing predicate. A separate, explicit moderation closure records its reason on the affected listing. | A saved link stops accepting applications immediately at expiry, even before the expiry worker marks the row. A suspension hides the business’s offers. An explicitly closed listing stays closed even if an admin later reinstates the business. |
| Apply or withdraw | Acquire business and listing locks in that order. Recheck standing and expiry in a fresh statement after lock acquisition, then insert. Reject applicants who own the business. The unique pair protects against duplicate or concurrent requests. Store the application, initial status event, audit and any notification atomically. Consent starts absent and requires a separate affirmative action. Withdrawal is a state transition on that row. | Repeated apply yields the existing record or an explicit duplicate response. A request after closure cannot succeed. |
| Reveal contact | On every reveal, authenticate an active owner of this listing's verified business. Require the current grant and a SUBMITTED, SHORTLISTED or ACCEPTED application. Log the authorized disclosure. Never embed a number in search, applicant lists, notifications or cacheable responses. | Revocation prevents the next reveal, including from another session. Data already viewed by the owner cannot be recalled. |
| Confirm an outcome | Record at most one attestation per party under the application lock. Distinguish an accepted application from a confirmed livelihood. Count one application when both attestations exist, in the month of the later timestamp. | Retries, multiple owners and a second report run do not double-count the match. One-sided reports stay unconfirmed. |

For a historical application, preserve the reviewed public terms against which it was submitted. A minimal design stores an immutable public terms snapshot on each approved review (no private file IDs or contact details). Persist that approved review ID on every resulting application. Enforce approval and the same listing with a composite FK, for example by referencing a snapshot relation keyed by `(opportunity_id, approved_review_id)` created only by the approval transaction. Close a published offer to change material terms. The replacement gets a new ID and passes moderation before taking applications.

## Query and operations plan

- For the locality feed, start with a partial B-tree index on `(locality_id, type, published_at DESC, id DESC)` for published rows, an index on `(status, expires_at)` for expiry sweeps, and an index on `business_id` for the owner and suspension paths. Recheck time in the query. A moving clock does not belong in a partial-index predicate.
- Use a GIN-indexed `tsvector` of title/description with PostgreSQL's `simple` configuration as a pilot baseline. Test independent Telugu and English fixtures for tokenization and relevance. Searching transcriptions or translations needs separate evidence and design. Store localized locality labels and index common structured filters first. Add spatial search when radius queries have a validated use.
- Index applications by `(opportunity_id, status, submitted_at, id)` and `(seeker_id, submitted_at, id)`, moderation queues by `(status, submitted_at, id)` on relevant relations, and notifications by recipient/time. Compare pay ranges only within a selected pay period. Verify query plans with pilot-scale data before extending the index set.
- Aggregate first owner response from the first qualifying owner transition and the submit timestamp. Calculate repeat posting by distinct approved offers per business. Use verified outcomes for the north star and distinct entities for dashboard counts. For a disputed outcome, retain its original attestations and record an audited reviewer correction linked to the application. Reporting excludes invalidated outcomes and records the adjustment against the original cohort. Record any manual pricing experiment in a separate restricted pilot ledger with explicit denominators.
- Separate runtime, migration, moderation and reporting privileges. Provide public projections with allowlisted fields. Scope private queries to the affected seeker, active owning business or authorized reviewer according to the endpoint. Expire access links promptly and make evidence unavailable after its authorized retention period. Final evidence requirements, deletion periods, account erasure and legal holds need policy review before collecting real documents.
- At implementation, use versioned migrations, apply them against both an empty database and a previous fixture, and verify restore from an encrypted backup. Use synthetic accounts, listings and evidence only. Test cross-business FKs, typed details, concurrent apply/review, expiry boundaries, revoked consent, outcome deduplication and absence of private fields in public projections.
