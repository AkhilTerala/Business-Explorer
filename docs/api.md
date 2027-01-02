# EB HTTP API design

**Application tracking workspace.** [OpenAPI 1.19.0](openapi.yaml) extends `GET /me/applications` and `GET /opportunities/{id}/applications` with optional `type=JOB|PARTNERSHIP|FRANCHISE` and `q`. Search accepts up to 100 UTF-16 code units, rejects control characters with 422, strips surrounding whitespace and matches a case-insensitive literal substring. Percent signs, underscores and exclamation marks are literal search characters. Seeker search uses the captured opportunity title and business name. Owner search uses only the submitted shared name and skills within the requested listing. Both routes retain their existing participant/ownership restrictions and newest-submission order. Each page adds `total` for all filters and `statusCounts` across every page retaining type and q but ignoring status. Missing statuses have zero counts. Page and counts use a repeatable-read snapshot. Cursors bind actor, listing, status, type and normalized q; changing a filter requires a new first page. Existing status-only cursors remain compatible. No database migration is required.

**Saved opportunity library.** [OpenAPI 1.18.0](openapi.yaml) extends `GET /me/saved-opportunities` with `availability=ALL|AVAILABLE|UNAVAILABLE` (default ALL), optional `type=JOB|PARTNERSHIP|FRANCHISE`, and a `total` across matching pages. The existing `opportunityId` lookup, newest-save ordering and pagination limits remain. Availability and category are read from the current public listing view. Unavailable references retain only opportunityId and savedAt with listing null. They cannot match a type filter; combining UNAVAILABLE with a type returns an empty page. Invalid enums return 422. Cursors bind actor, opportunityId, availability and type, with existing unfiltered cursors remaining valid. A deadline crossing between reads can shorten a filtered page; continue with nextCursor when present. PUT and DELETE retain their existing visibility, CSRF and idempotency rules. No database migration is required.

**Owner opportunity workspace.** [OpenAPI 1.17.0](openapi.yaml) extends the authenticated `GET /businesses/{id}/opportunities` with optional `status=DRAFT|PENDING|PUBLISHED|CLOSED|EXPIRED` and `type=JOB|PARTNERSHIP|FRANCHISE`. Only a current owner can read it. Invalid enum values return 422. The response retains `items` and `nextCursor` and adds `total` for both filters and `statusCounts` for the selected type across all statuses, including zeros. Counts ignore pagination. A published listing whose deadline has passed is returned and counted as EXPIRED before the expiry worker persists that state. Drafts and pending reviews retain their workflow status after a deadline passes. The existing descending creation-time/ID order and 20-item default remain. Filtered cursors are bound to actor, business, status and type; restart pagination when filters change. Counts and rows reflect their respective database reads and can change during concurrent updates. No schema migration is required.

**Session 8.2.** If a deadline passes before publication can capture the approved terms, POST /admin/opportunities/{id}/decision returns 409 `DEADLINE_PASSED`. The pending listing keeps its previous version and can be returned for correction. A concurrent suspension that wins the business lock prevents publication with 409 `VERIFICATION_REQUIRED`. Read the latest receipt using GET /applications/{id} after an interrupted decision or a 412 conflict. A read never repeats a decision.

**Session 8.1.** API responses including authorization errors use `Cache-Control: no-store`, `Referrer-Policy: no-referrer`, `X-Content-Type-Options: nosniff` and `X-Frame-Options: DENY`. The Content Security Policy denies resource loads, forms, base URLs and framing, and sandboxes direct navigation to responses. Evidence stays an attachment. Request and response bodies are unchanged.

**Session 7.2.** [OpenAPI 1.14.0](openapi.yaml) extends GET /opportunities. Repeat `localityId` for a union of up to 12 distinct enabled UUIDs. Omission searches all enabled localities. Duplicate, unknown or disabled IDs return 422. Order is immaterial to the cursor. Each page includes `total` for the selected areas and `localityCounts` with a `localityId` and `count` for each enabled area, including zero. Counts ignore pagination. Per-area counts retain all filters except the area selection. Match IDs to GET /localities for labels.

**Session 7.1.** [OpenAPI 1.13.0](openapi.yaml) adds optional `sort=NEWEST|RELEVANCE` to GET /opportunities. RELEVANCE requires a nonblank q (422 otherwise). All query terms must match across the title, business name or category, job skills, partnership role, English or Telugu locality labels and description. Terms of two or more characters match word prefixes. Single characters match whole tokens. Punctuation-only searches yield no hits. Best match puts complete title coverage first, then coverage without the description, then remaining matches. Within each group the newest order applies. Send the same filters and order with each opaque cursor.

**Session 6.3.** [OpenAPI 1.12.0](openapi.yaml) adds ADMIN-only GET /admin/accounts with status (ACTIVE by default), optional accountId and the standard cursor. GET /admin/accounts/{id} supplies the version ETag. POST /admin/accounts/{id}/status-changes requires CSRF and If-Match. The body pairs SUSPENDED with FRAUD, HARASSMENT or SPAM, or ACTIVE with REVIEW_CLEARED. A matching current status is a 409. Staff accounts are unavailable (404). GET /admin/audit-events accepts optional subjectId and requestId and returns a cursor page of staff decisions, newest first. No narrative, report author, contact details or delivery events are included.

**Session 6.2.** POST /reports accepts BUSINESS or OPPORTUNITY, a targetId, reason and description (empty allowed, up to 1,000 characters). Duplicate open complaints return 409. GET /me/reports and /admin/reports return cursor pages without narratives. The latter accepts status (OPEN by default) and optional targetId. Only an independent reviewer can read /admin/reports/{id} and resolve with its If-Match. A decision requires a finding, private reason and action. A substantiated decision may also enforce against the inspected target with a separate ownerReason and targetTag from GET /admin/businesses/{id} or GET /admin/opportunities/{id}. The standalone suspension endpoint requires the business ETag. All writes require CSRF. See [OpenAPI](openapi.yaml).

**Session 6.1.** GET /admin/metrics requires ADMIN and dates from (inclusive) and to (exclusive) in Asia/Kolkata, 1–366 days. Optional type and enabled localityId filter live listings, their businesses, applications and outcomes. The overview always returns global verified and registered seeker counts and the independent reviewer’s current queue sizes. Activity includes cohort size, unanswered count, nullable median minutes and a nullable 30-day match count. Outcomes use confirmation date independently of submission date.

**Session 5.4.** PUT /applications/{id}/outcome-confirmations/me requires an authenticated participant, CSRF and an explicit true confirmation. The server derives the party and requires ACCEPTED, including after listing closure. Unrelated callers receive 404 and earlier or rejected applications return 409. Repeating a confirmation preserves its first timestamp. Application detail includes outcome, null before acceptance. Only the participant’s own confirmation flag and the bilateral result are exposed.

**Session 5.3.** Detail includes contactGranted and contactAvailable. GET /applications/{id}/contact-consent is applicant-only. Its ETag covers the permission sequence and business version. Before an eligible grant, the private preview includes the applicant’s own number. PUT requires that ETag and `{"granted":true,"noticeVersion":"phone-introduction-v1"}`. DELETE returns 204 with the resulting ETag. A stale ETag returns 412. Neither write copies the number into the response. Eligibility is checked separately on each reveal, including when an owner uses an older screen. GET /applications/{id}/contact returns only phone, with no-store, and logs the disclosure. A related owner without permission receives 403. Unrelated users receive 404.

**Session 5.2.** The application submission, tracking, applicant queue, detail, status changes and in-app notification routes below are implemented. GET /opportunities/{id}/application-preview returns the seeker’s shareable candidate, own-business flag and nullable existingId. Its ETag identifies the current profile. The web client supplies it as an optional If-Match on submission so profile edits require a fresh review. A duplicate returns 409 with existingId even after withdrawal. Self-application returns 403. Detail returns the application, applicant-side flag, current business verification and participant history. Unrelated readers receive 404. An owner decision requires current verification. A status change needs the application ETag. Invalid transitions return 409. Notifications can be read again without changing readAt. Contact permission and outcome confirmations are separate operations.

**Session 5.1.** GET /me/saved-opportunities returns private, newest-first entries with opportunityId, savedAt and the current public listing or null. Filter by opportunityId to check a single save. PUT requires visibility and returns 404 if unavailable. DELETE also works after removal from discovery. Both writes require CSRF, return 204 and are idempotent.

**Session 4.3 · Closure and expiry.** Both close routes use the current management or reviewer detail ETag and a nonblank reason of up to 500 characters. A successful close returns CLOSED with a private closure time and reason. The reviewer list accepts status PENDING (default) or PUBLISHED, the latter ordered by publication time and ID descending. The same reviewer independence rule applies to both. Only a currently published, unexpired offer can be closed. The service uses database time to suppress expired offers regardless of scheduler timing. Pending submissions past their deadline must be returned for correction.

**Session 4.2 · Review and publication.** The submit and admin listing endpoints in the moderation table are implemented. Submit and decision use the current owner and admin detail ETags respectively. An owner can only submit complete terms for a verified business. The independent queue orders pending submissions by submission time then ID descending. The reviewer sends PUBLISH or RETURN with a reason of up to 500 characters. Returned drafts can be corrected and resubmitted. Each decision records its submitted version. The private detail includes the latest submission time and decision feedback.

Franchise owners use the same private upload route with kind `SAMPLE_FRANCHISE` and exact ASCII sample `EB SAMPLE FRANCHISE\n<business UUID>\n<business version>\n`. Set `details.authorizationEvidenceId` to the receipt on the franchise draft. Registration samples and reused files are rejected. An independent reviewer must inspect authorization via the existing evidence route before publishing. Return clears the draft reference. Public responses never include it.

**Session 4.1 · Owner drafts.** The versioned contract now includes POST and GET /businesses/{id}/opportunities and GET and PATCH /opportunities/{id}/management. Only active owners can read these resources. A suspended business cannot write. Creation requires a category, title (120 characters), description (2,000), enabled locality, language and future expiry. Category terms can be incomplete. A supplied money range always needs both bounds in integer paise. PATCH requires the management ETag, retains omitted fields and replaces a supplied details object as a unit. The owner list uses descending creation time and ID. The public endpoints still filter out drafts.

**Implemented in Session 3.** Business registration, owner list, management, evidence, history and verification review endpoints below are implemented in [OpenAPI 1.2.0](openapi.yaml). Session 6 adds administration and suspension.

- Create with nonblank `name` (100), `category` (60), enabled `localityId` and `description` (600). Public fields are single paragraphs. Checks reject control characters and common phone, email and URL patterns. Reviewers still need to inspect the text. PATCH supplies one or more changed fields. Omission preserves a field and null is invalid. Read `profile`, `status` and nullable `pendingRequestId` on the owner view. A PENDING business without an active request is ready for submission.
- Local evidence accepts one multipart `file` of type `text/plain` and `kind=SAMPLE_REGISTRATION`, up to 512 bytes and 4 KB for the request. The only accepted body is the ASCII string `EB SAMPLE REGISTRATION\n<business UUID>\n<version>\n` with LF line endings. POST one cleared ID in `evidenceIds` with the current management ETag in `If-Match`. A duplicate pending submission returns 409 with `existingId`. Editing during review returns 409 with a current ETag.
- Owner history and the admin queue return the submitted profile snapshot and owner-facing reason. Queue status defaults to PENDING and also accepts APPROVED or REJECTED. Page by descending timestamp and UUID with cursors scoped to actor, route and filters.
- Independent reviewers obtain the case ETag and `evidenceId` from admin detail. Reading evidence is logged and permitted only while the request and business are pending. A decision requires that reviewer to have read the sample, the case ETag, APPROVE or REJECT and a nonblank reason up to 500 characters. Missing inspection returns 409. Concurrent decisions using the same ETag produce one success and one 412. Owners, including owners with the admin role, cannot review their own submissions.

**Implemented in Session 2.** GET /session returns `csrfToken`, nullable `user` and `deliveryMode`. The session cookie is `__Host-EB` over HTTPS and `EB_LOCAL` for local development. Send the cookie and `X-CSRF-Token` for all writes. POST /auth/otp/challenges returns 202 with a challenge ID and expiry. POST /auth/otp/verify returns 200 with the replacement session and CSRF token. DELETE /session revokes the session and returns 204. The local-only test harness POST /local/inbox accepts `{challengeId}` once from the requesting guest using the same CSRF rules. It is excluded from the public specification.

Codes expire in five minutes. A resend supersedes the current browser’s previous code. Five failed guesses consume a challenge. In ten minutes a destination permits three challenges and ten failed guesses, a guest session permits six sends. Invalid or expired codes return 422, throttling returns 429 with Retry-After, and missing delivery returns 503. The local adapter accepts only +12025550100 through +12025550199. The non-local configuration has no provider.

GET /me returns the current profile and ETag. PATCH /me requires that ETag in If-Match (428 if absent, 412 if stale). Omitted values are retained. Clear `localityId` or `investmentBudgetPaise` with null and replace tags with arrays of up to 20 nonblank strings of at most 50 characters. Supply `experience` as text up to 500 characters, or an empty string to clear it. A supplied name must be nonblank and at most 80 characters. Unknown fields and malformed JSON return 400. Contact, account status, IDs and roles cannot be assigned via profile edits.

**Implemented in Session 1.** The [OpenAPI contract](openapi.yaml) covers GET /localities, GET /opportunities, GET /opportunities/{id} and GET /businesses/{id}. All use the prefix below. The locality catalogue fits on one page. Search returns the same allowlisted representation as detail. Public business summaries include a boolean `sample` marker. Verification on a sample is fictional. Other routes beyond Sessions 1–3 describe the target design.

Try `GET /api/v1/opportunities?type=JOB&q=cafe&limit=1`. Use `nextCursor` unchanged and repeat the same filters. After an API restart or an invalid cursor (400), start again without a cursor. Search normalizes Unicode, strips surrounding whitespace and accepts up to 100 UTF-16 code units without control characters. Matching ignores case and decomposed Latin accents. See 7.1 for fields and ranking. Both wages and investments use inclusive overlap within the selected unit. The maximum paise value is 9,007,199,254,740,991. Invalid filters return 422. Absent and hidden records both return 404.

**Foundation draft for review.** These are proposed contracts for the React PWA and Spring Boot service. Paths below are relative to `/api/v1`. The first slice runs from business registration through a reviewed job, local discovery and a submitted application. The same contract supports an expression of interest in a partnership or franchise.

## Shared conventions

| Concern | Contract |
| --- | --- |
| Representation | UTF-8 JSON with camelCase fields. Resource identifiers are UUID strings. Return RFC 3339 timestamps in UTC. `language` and `contentLanguage` accept `en` or `te`. UI language and the original language of a listing are independent. |
| Money | All monetary amounts are non-negative integer INR paise. A range is inclusive and has `minPaise <= maxPaise`. For example, 1,800,000 paise represents ₹18,000. Pay period is required for a job, and capital and investment use a one-time range. |
| Identity | Same-origin, server-managed opaque session in a Secure, HttpOnly, SameSite cookie. `GET /session` establishes an anonymous session if needed and returns a CSRF token plus the signed-in user summary when available. Send the token as `X-CSRF-Token` on unsafe methods, including OTP requests. Rotate the session and token after login. |
| Access | Public reads use a public response projection. Signed-in users act on their own records. Business operations check current membership and the permission on that business. Admin operations require a server-assigned admin role. Reviewers cannot approve their own business or its listings. Derive actor, role, business and applicant relationships on the server. |
| Lists | Lists return `{"items": [], "nextCursor": null}`. Optional `limit` defaults to 20, maximum 50. `cursor` is opaque and bound to filters and sort. By default discovery sorts by publication time descending, then ID descending. Filtering to visible rows is repeated on every page. An invalid cursor returns 400. |
| Writes | Creation returns 201 with `Location` and the created representation. Updates/commands return 200 with the updated representation unless specified. DELETE returns 204. Resource GETs and mutations of editable resources return a strong `ETag` for that version. PATCH, submit, close, suspend, verification/listing decision, application status change, contact-consent mutation and report resolution require the relevant management/detail ETag in `If-Match`. Read the business version from its owner or admin detail and the verification-request version from admin request detail. A list or public representation cannot supply a write precondition. A missing precondition returns 428, a stale version returns 412. Reload and show conflicts before resubmitting. |
| Retries | Creates, session, evidence upload, bookmark, outcome confirmation and notification-read operations use no If-Match. Repeated identical PUTs for bookmarks, consent, outcomes and notification reads have the same logical effect. One application per seeker/listing and one active review request per business are database-enforced. A duplicate create with either invariant returns 409 and the existing record ID if the caller may read it. An admin's repeated or competing decision cannot emit a second decision event. |
| Privacy | Authenticated responses, anonymous session bootstrap and OTP exchanges use `Cache-Control: no-store`. Public JSON excludes contact, evidence, verification review notes and applicant data. Logs exclude OTPs, cookies, contact fields, document contents, free-text applications and search strings. |

## Accounts, discovery and business profiles

| Method and path | Caller and input | Success |
| --- | --- | --- |
| GET /session | Any visitor | CSRF token and nullable user summary |
| POST /auth/otp/challenges | Visitor sends `phone` in E.164 form | 202 with `challengeId` and expiration. Same response shape for existing and new accounts. Throttle sends and verification attempts. |
| POST /auth/otp/verify | Visitor sends `challengeId, code` | 200 with authenticated session summary and fresh CSRF token. A new account can complete onboarding. Codes expire and can be consumed once. |
| DELETE /session | Signed in | Session invalidated |
| GET, PATCH /me | Signed in. PATCH accepts `displayName, localityId, language, skills, interests, investmentBudgetPaise`. Each supplied list replaces that list. Budget is the optional maximum one-time investment in INR paise (integer, at least zero). A null budget clears it. | Own profile. Budget and contact are private. A user cannot assign business membership or admin rights here. |
| GET /localities | Any visitor | Enabled pilot localities with stable IDs and available English/Telugu labels |
| POST /businesses | Signed in. Supply `name, category, localityId, description`. | Business in PENDING and founder's owner membership, created atomically |
| GET /me/businesses | Signed in | Own businesses with review status and available actions |
| GET /businesses/{id} | Any visitor for a VERIFIED business | Public profile, category, locality, verification status and public listing search link |
| GET, PATCH /businesses/{id}/management | Owner | Full editable business fields and current review status. Evidence-related identity changes require fresh review before publication continues. |
| GET /opportunities | Any visitor. Optional `businessId, localityId, type, q, sort, contentLanguage` plus type-specific filters below | Matching published summaries with business name, category, locality, type, visible terms, publication and expiry times |
| GET /opportunities/{id} | Any visitor | Public opportunity detail, including terms, source language and verified business summary |

Discovery always requires a VERIFIED business, PUBLISHED listing and a future expiry at request time. A closed, expired, suspended or unreviewed entry drops out of search and public detail immediately. Filtering by a business applies the same rule. Public queries never return a private management record by ID. The owner's management view remains available for corrections. Historical applications retain status and a limited listing reference.

## Evidence, publishing and moderation

| Method and path | Caller and input | Success |
| --- | --- | --- |
| POST /businesses/{id}/evidence | Owner. Authenticated multipart upload of one file with `kind`. Enforce type, inspected contents and size limits. | Private evidence ID and processing state. Evidence can be referenced only after validation and only for this business. |
| POST /businesses/{id}/verification-requests | Owner supplies `evidenceIds` belonging to this business. | Pending request ID. Incomplete evidence or suspended business cannot submit. Rejected applicants can resubmit with corrections. |
| GET /businesses/{id}/verification-requests | Owner | Request history, status and owner-facing correction reason |
| GET /admin/verification-requests | Admin filters by status | Review queue |
| GET /admin/verification-requests/{id} | Admin | Request version, metadata and private evidence references |
| GET /admin/evidence/{id}/content | Authorized reviewer with review context | Audited byte stream with safe download headers. Private object keys are never exposed. |
| POST /admin/verification-requests/{id}/decision | Admin sends `decision: APPROVE or REJECT` and a reason. | Atomic request decision, VERIFIED or REJECTED business status and audit event |
| GET /admin/businesses/{id} | Authorized admin | Business profile, standing, version, suspension reason and pending review reference |
| POST /admin/businesses/{id}/suspend | Admin supplies a reason and business version | SUSPENDED business and immediate public visibility removal. Explicitly closed listings remain closed even if the business later qualifies again. |
| POST /businesses/{id}/opportunities | Owner sends a typed opportunity payload. | DRAFT with ID and version |
| GET /businesses/{id}/opportunities | Owner | Own entries in every status |
| GET, PATCH /opportunities/{id}/management | Owner. Edit a DRAFT. | Management projection includes review feedback. Type is immutable after creation. |
| POST /opportunities/{id}/submit | Owner submits complete DRAFT for VERIFIED business. | PENDING. Validate required terms, expiry and evidence ownership. |
| GET /admin/opportunities | Admin can filter by status | Listing moderation queue |
| GET /admin/opportunities/{id} | Admin | Moderation detail and version, including any franchise authority evidence reference |
| POST /admin/opportunities/{id}/decision | Admin sends `decision: PUBLISH or RETURN` and a reason. | PUBLISH rechecks business verification, terms, expiry and evidence. RETURN moves a pending listing to DRAFT with feedback. |
| POST /opportunities/{id}/close | Owner sends a reason on an active published listing | CLOSED. Stops new applications. |
| POST /admin/opportunities/{id}/close | Admin supplies moderation reason | CLOSED on a live listing, with an audit trail. Use RETURN during pending review. |

For the pilot, corrections to published terms go through closure and a newly reviewed listing. Existing applicants can still see their history. Expiry is a server operation. A periodic job records EXPIRED and immediate reads/writes also compare the expiry with database time.

### Listing and search payloads

A draft can hold incomplete detail fields. The common create shape is `{type, title, description, localityId, contentLanguage, expiresAt, details}`. The request path supplies business identity. In the following illustrative job request the worker would receive ₹18,000–22,000 per month.

```json
{
  "type": "JOB",
  "title": "Cafe shift supervisor",
  "description": "Coordinate counter service and train two team members.",
  "localityId": "8975a5c9-3345-4576-b0c4-b1fb0b210703",
  "contentLanguage": "en",
  "expiresAt": "2027-02-01T12:00:00Z",
  "details": {
    "employmentType": "FULL_TIME",
    "pay": {"minPaise": 1800000, "maxPaise": 2200000},
    "payPeriod": "MONTH",
    "workHours": "09:00–17:00 local time, six days per week",
    "skills": ["customer service", "shift planning"]
  }
}
```

| Type | Required details at submission | Search |
| --- | --- | --- |
| JOB | `employmentType` (FULL_TIME, PART_TIME, DAILY_WAGE), `pay`, `payPeriod`, `workHours`, `skills` | Filter by employment type. Pay minimum must be positive at submission. An optional pay filter requires a matching pay period. Proposed units are HOUR, DAY, WEEK and MONTH. |
| PARTNERSHIP | `role, capital, ownershipTerms, profitTerms`. State the work expected and proposed terms. Explicit zero represents no required contribution. | Filter capital by inclusive overlap with an optional investment range. |
| FRANCHISE | `investment, authorizationSummary, authorizationEvidenceId`. A reviewer checks private evidence. Only the summary is public. | Filter by inclusive overlap with an optional investment range. |

Use query fields `employmentType, payPeriod, minPayPaise, maxPayPaise` with `type=JOB`. Use `minInvestmentPaise, maxInvestmentPaise` with `type=PARTNERSHIP` or `type=FRANCHISE`. Either bound may be omitted for an open-ended filter. Reject conflicting filters or details for another type with 422. A partnership or franchise interest initiates an introduction. It conveys no payment, purchase or binding acceptance of business terms.

## Applications, consent and outcomes

| Method and path | Caller and input | Success |
| --- | --- | --- |
| PUT, DELETE /me/saved-opportunities/{opportunityId} | Seeker. PUT requires a visible listing. DELETE also works for a stale reference. | 204. A repeated operation has the same effect. |
| GET /me/saved-opportunities | Seeker | Saved summaries or an unavailable placeholder for a listing removed from discovery |
| POST /opportunities/{id}/applications | Seeker sends `{}` to apply or express interest. Client cannot set applicant ID, status or consent. | 201 with application ID, opportunity ID and type, created time, SUBMITTED status and version. A contact grant is initially absent. |
| GET /me/applications | Seeker optionally filters by status | Own tracking summaries |
| GET /opportunities/{id}/applications | Owning business optionally filters by status | Applicant queue with display names and relevant skills. Excludes underlying phone numbers and investment budgets. |
| GET /applications/{id} | Applicant or owning business | Current status, authorized summary, contact-sharing state, outcome confirmation state and chronological status changes |
| POST /applications/{id}/status-changes | Owning business sends `to: SHORTLISTED, ACCEPTED or REJECTED`. Applicant sends `to: WITHDRAWN`. Supply application version. | Updated application and timestamped history. Send an in-app update to the other party. |
| GET /applications/{id}/contact-consent | Applicant | Current sharing state and a consent-specific ETag, including for the initial ungranted state. |
| PUT, DELETE /applications/{id}/contact-consent | Applicant supplies the consent ETag. PUT requires explicit affirmative action and the shown notice version, scoped to this business and application. DELETE revokes permission. | Current grant state for PUT, 204 for DELETE. Preserve timestamps for grant and revocation. |
| GET /applications/{id}/contact | Owning business requests a fresh disclosure | If allowed, return only the contact field covered by the grant (pilot proposal: phone). Record every disclosure. Return 403 to a related owner without current permission. |
| PUT /applications/{id}/outcome-confirmations/me | Applicant or owning business on an ACCEPTED application sends `{"confirmed":true}` after a real start or concluded deal. Derive the party from authenticated relationships. | `{"ownConfirmed":true,"bothConfirmed":false,"confirmedAt":null}` until both sides confirm. Then set confirmedAt to the second affirmation time and count once. |

**State guards.** SUBMITTED can progress to SHORTLISTED or REJECTED. SHORTLISTED can progress to ACCEPTED or REJECTED. An applicant can withdraw from SUBMITTED or SHORTLISTED. ACCEPTED, REJECTED and WITHDRAWN are terminal application states. An accepted introduction allows outcome follow-up even after the listing closes. An owner cannot apply to their own business. A single person cannot count as both parties in a confirmation. Same-party duplicate confirmations preserve the original timestamp. A participant who cannot affirm leaves the outcome unconfirmed. A participant disputing a recorded outcome can contact a reviewer with the application reference for investigation and a recorded correction before reporting.

**Disclosure guard.** Recheck active membership, VERIFIED business, eligible application, and the current applicant grant on every reveal. Limit eligibility to SUBMITTED, SHORTLISTED or ACCEPTED. Rejection, withdrawal and business suspension block future reveals. A seeker can still revoke a prior grant. A delayed grant with a pre-revocation ETag fails. After an ambiguous write, read the current state before asking the seeker to confirm any new disclosure. Listing or verification evidence never travels with an application. Document granting consent separately from applying, so a seeker can decline and still apply.

**Application race.** Recheck business verification, listing PUBLISHED state and future expiry inside the same transaction that creates the application. If an application already exists for this seeker and opportunity, return 409 `APPLICATION_EXISTS` with the authorized existing ID. If the listing becomes unavailable before submission, return 409 `OPPORTUNITY_UNAVAILABLE`. The UI can then show status or refresh discovery without interpreting a network retry as another application.

## Trust operations and pilot measurement

| Method and path | Caller and input | Success |
| --- | --- | --- |
| POST /reports | Signed-in user supplies `targetType, targetId, reason, description`. Targets are businesses or opportunities the caller can identify. | 201 with report ID and open status. Keep the reporter's identity private from the reported business. |
| GET /me/reports | Reporter | Own report references and public-safe resolution status |
| GET /admin/reports and GET /admin/reports/{id} | Admin filters queue by status or opens a case | Report, target reference and prior decisions where authorized |
| POST /admin/reports/{id}/resolve | Admin sends disposition and reason, with current case version. If enforcement is needed, use the audited listing close or business suspension operation before recording resolution. | Reviewed case, resolution and audit reference |
| GET /me/notifications | Signed in | In-app events visible to the recipient with create time, read state and authorized resource reference |
| PUT /me/notifications/{id}/read | Recipient | Read state. Repeat reads preserve the first read time. |
| GET /admin/metrics | Authorized pilot staff pass `from, to` as dates and optional locality/type | Aggregates for verified supply, active listings, applications, responses, reports and confirmed outcomes. Use half-open date boundaries in Asia/Kolkata and report definitions from the PRD. Restrict small-segment exports per the agreed privacy policy. |

## Error contract and acceptance examples

Return `application/problem+json` with `type, title, status, code, traceId` and optional `fieldErrors`. Error codes are stable for translation. Omit sensitive input values. A range error could return the following body with HTTP 422.

```json
{
  "type": "urn:eb:problem:validation",
  "title": "Some listing details need correction",
  "status": 422,
  "code": "VALIDATION_ERROR",
  "traceId": "e62385b3",
  "fieldErrors": [{"field": "details.pay.maxPaise", "code": "BELOW_MINIMUM"}]
}
```

| Condition | HTTP result |
| --- | --- |
| Malformed JSON or cursor | 400 |
| Session missing or expired on a protected route | 401 |
| CSRF check fails, disallowed action on a known resource, or eligible owner lacks contact consent | 403 |
| Missing resource, hidden public listing or access to another business's private record | 404 |
| Duplicate application, incompatible state or listing became unavailable | 409 |
| Stale version or missing `If-Match` | 412 or 428 respectively |
| Invalid field or mismatched type-specific details | 422 with field errors |
| OTP send/verify or another limited action exceeded its allowance | 429 with `Retry-After` |

For the first contract test, create a business and private synthetic evidence, approve verification, then submit the example job and publish it as a reviewer. Search the specified locality as a guest, apply as a new seeker and retrieve the same application from both tracking views. Check all of the following before advancing the pilot.

* Two concurrent applications create one record. A stale moderation decision keeps the accepted version.
* A second owner gets 404 for another business's applicant details. The right owner receives 403 for contact until the grant and again after revocation. Replaying the earlier grant fails its precondition.
* A closed, expired or suspended listing disappears from discovery and rejects new applications. Existing participants can read their allowed tracking record.
* Partnership and franchise interests use their own type in every public and tracking projection. Publication of cross-type details or a franchise without authorization evidence fails.
* One accepted application yields zero confirmed outcomes after one party responds and exactly one after the other confirms. Repeated requests keep that total stable.

Before implementation, freeze enum spellings, limits and examples alongside the versioned schema in an OpenAPI document. Exercise them against the Spring contracts and TypeScript client in CI when the vertical slice exists. Production OTP, evidence retention, review criteria and privacy notices depend on founder and specialist review.

## Session 8.7 · Service health

GET /api/v1/health/live and GET /api/v1/health/ready are public, uncached probes. Their complete JSON body is a status field with UP on HTTP 200 or DOWN on HTTP 503. Health failures use this probe response instead of the normal problem document. No database address, credentials, stack trace or component details are returned. Only GET is public. Probes bypass session resolution so a stale cookie cannot make liveness depend on PostgreSQL.

Liveness follows Spring application availability. Readiness also requires accepting traffic and a successful database connection validation. Hikari connection acquisition is capped at three seconds and connection validation uses two seconds. The shorter acquisition timeout also makes ordinary requests fail sooner when the pool cannot supply a connection. Readiness does not establish external-provider health or successful marketplace writes. The synthetic service checker exercises a public discovery read separately.

## Notification inbox

GET /api/v1/me/notifications accepts unread=true to select unread updates. The default includes all updates. Pagination cursors are tied to the account and selected filter. GET /api/v1/me/notifications/summary returns the authenticated account's unread count. PUT /api/v1/me/notifications/read marks all currently accessible unread notifications as read and returns the current count. The write requires the session CSRF token and is idempotent. New notifications committed concurrently may remain unread. All three operations preserve the existing seeker or active-owner visibility rules. No endpoint exposes another account's count or embeds private contact fields.
