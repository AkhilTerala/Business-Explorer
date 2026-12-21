# EB — Explore Business | Product requirements

**Session 7.2.** F06. Guests can include multiple pilot localities, compare counts even with no matches in their selected area, and share the same search. Locality membership is exact. Distances and travel times remain unmeasured.

**Session 7.1.** F05–F06. Guests can combine partial words from public listing fields and optionally prioritize title and skill matches. Locality names are searchable in both supported scripts. Listing text stays in its original language.

**Session 6.3.** The local reviewer can inspect non-staff account IDs, creation dates, access status and active ownership. A reason is required to suspend or restore access. Business standing is independent. Staff roles are outside the directory. The decision history includes administrative actions only. Real enforcement and appeals require an approved operations policy.

**Session 6.2.** F11. Signed-in users can report a public opportunity or verified business. An applicant can report a former listing from a receipt. Each user may have one open case per target. Reviewers cannot adjudicate their own reports or reports concerning businesses they owned. The synthetic demo supports a reasoned dismissal or substantiation, permanent listing closure and suspension of a verified business. Restoration policy and appeals require operational review.

**Session 6.1.** F12–F13. The reviewer dashboard measures confirmed outcomes by type, active supply, verification and moderation queues, unanswered share and median first decision. A full 30-day observation window after the cohort closes is required to display its match rate. No paid conversion tracking is enabled.

**Session 5.4 · F12.** Both participants can independently confirm an accepted introduction. The local demo records fictional confirmations only. A single response or an acceptance alone contributes zero confirmed outcomes. Session 6 adds reporting. Dispute correction remains future work.

**Session 5.3 · F09.** A seeker can grant and revoke phone access for an individual application. Revocation blocks the next request. Rejection, withdrawal, inactive membership and loss of verified standing also block disclosure. Only synthetic numbers are supported in this demo.

**Session 5.1–5.2 · F07–F10 and in-app updates.** Seekers can save opportunities, send one application per listing and withdraw while eligible. Owners can review applicants, shortlist, accept or reject. Both sides retain history when listings leave discovery. Contact sharing is separate from submission.

**Session 4 · F04.** Owners draft all three opportunity types. The server screens obvious contact details and selected prohibited claims before review. Independent reviewers check the actual content, inspect sample franchise authority and either publish or request corrections. Automated text checks are incomplete and require human review. This workflow uses fictional data only.

**Session 3 scope (F02, F03).** A signed-in user registers a fictional business and becomes its first owner. Only active owners can manage it. An independent local reviewer opens a generated sample, checks the profile and approves or requests changes with a reason. Owners can correct and resubmit. Any change to public fields requires new approval. Real-world identity checks, accepted document types, appeals and retention remain open.

**Session 2 scope (F01, Q01).** The local flow registers a seeker on first code verification, restores their profile on subsequent sign-ins and supports signing out. Profile updates include an optional 500-character experience summary alongside the existing preferences. A blank investment ceiling clears the preference. Zero explicitly represents no upfront capital. Roles come from the server. Business authority and reviewer workflows remain outside this session.

**Session 1 scope (F05, F06).** Guests can compare public terms, search the three categories, select a locality, open active offers and inspect a verified business’s other offers. The English and Telugu UI keeps the author’s original language. Synthetic examples exercise the read side only. Submission checks, private verification and the rest of the pilot workflow remain proposed.

Foundation draft 0.1 · 18 November 2026 · Founder review

## Product and pilot

A person in a neighbourhood should be able to find a nearby way to earn a living, understand its terms and get a response from a real business. A business should be able to hire a worker, find a working partner and introduce a franchise through one profile. EB facilitates discovery and introductions. Parties handle employment, contracts and investment independently.

The founder brief establishes the livelihood mission, a shared business profile, three MVP opportunity types, free seeker applications, evidence-based verification and a prohibition on candidate deposits, guaranteed returns and investment custody. The current build direction specifies React, TypeScript, Java, Spring Boot and PostgreSQL. “EB — Explore Business” is the working name. Workflow details and targets below are proposals for review.

| Participant | Job to be done | Pilot evidence of value |
|---|---|---|
| Local seeker | Compare hours, wages and locality, apply and track the answer in a preferred language | Can explain the terms before applying and report whether work actually started |
| Prospective working partner or franchise operator | Compare the role, capital at risk and proposed terms before requesting an introduction | Can distinguish an investment from a wage and decide about sharing contact |
| Owner or authorized business representative | Reuse one verified identity, post several needs and reach interested people | Responds to applicants and returns to post a second opportunity |
| EB reviewer | Check evidence, moderate listings and act on reports with a recorded reason | Can reconstruct a decision and remove public visibility promptly |

**Pilot hypothesis.** Start supply-first in one Hyderabad commercial cluster selected from areas such as Kukatpally, KPHB and Miyapur. Focus on cafés/restaurants, retail, salons, workshops and other small businesses. Support Telugu and English. Exact boundaries, interview results and willingness to pay remain open.

**Commercial experiment.** Keep discovery and applications free for seekers. Offer a limited free business tier and test willingness to pay for ₹499/month subscriptions and ₹99–299 promotions. The free allowance, price and promotional placement need testing. Verification has the same evidence standard for every business. Record any future sponsored placement explicitly. Assisted hiring and franchise lead fees are later experiments. Product billing and handling money fall outside the first releases.

**Later opportunities.** Independent services and advisory, setup guides, dealerships, distributorships, business or equipment sales, B2B supply, location intelligence, forecasting and calculators belong in discovery after the pilot. Assess data coverage and accuracy before giving business or location recommendations.

## Functional requirements and acceptance

All rows are proposed MVP acceptance criteria. The roadmap sequences their delivery.

| ID | Capability | An observable acceptance check |
|---|---|---|
| F01 | Registration, sign-in and preferences | A seeker can register, select a locality and Telugu or English, record skills/interests and leave the investment budget empty. Signing in again restores their preferences. Public browsing works before registration. |
| F02 | Business identity and ownership | An owner creates a private pending profile with category and locality. After verification, jobs, partnerships and franchises reference the same public business identity. A different owner cannot manage its profile or applicants. |
| F03 | Verification and re-review | An owner submits private evidence. An authorized reviewer records approval or rejection with a reason and history. The owner sees the result and can correct a rejection. Only a currently verified business qualifies for publication. |
| F04 | Compose and moderate a listing | An owner can save a draft, submit it and see a review result. Show a public listing only after approval, while its business is verified and before expiry. A reviewer can return a submission with actionable feedback. |
| F05 | Type-specific terms | Jobs distinguish full-time, part-time and daily-wage work, specify pay range, pay period, hours and skills. Partnerships describe the working role, expected capital and proposed ownership/profit terms. Franchises state investment range and authorization details. Reject inverted ranges and missing required terms at submission. |
| F06 | Local discovery | Filter by locality, opportunity type and relevant terms, search by text, open the business profile and inspect its active opportunities. Every result names its type. Expired or suspended supply disappears from search and direct public links. |
| F07 | Saved opportunities | A signed-in seeker can save and unsave across sessions. Repeated saves produce one entry. A saved item becoming unavailable no longer offers an active application action. |
| F08 | Apply or express interest | A signed-in seeker applies to a published live job or expresses interest in a partnership/franchise. A retry creates at most one application per seeker/listing. The application appears in tracking and the correct business inbox. |
| F09 | Manage an application and contact | A business can review, shortlist, accept or reject; an eligible seeker can withdraw. Both see status. Sharing a contact is a separate, explicit and revocable choice for that application. A fresh contact request after revocation fails. |
| F10 | Close or expire | Owners can close an opportunity; time passing its expiry prevents new applications even if scheduled cleanup is delayed. Existing participants can track the history. |
| F11 | Report, investigate, suspend | A signed-in participant can report abusive content. An admin can record a disposition and suspend a business or close a fraudulent listing. Public discovery and applications reflect enforcement. Maintain an audit history of decisions. |
| F12 | Updates and outcomes | Participants can see application updates in the product and independently confirm a real-world outcome on an accepted application. Counting requires both confirmations and counts a given application once. |
| F13 | Pilot operations | Authorized staff can follow verification, response times, report queues and aggregate outcomes without exporting private evidence or contact data into analytics. Review these measures during the pilot. |

## Proposed quality targets

Use these as release criteria to calibrate with pilot traffic, devices and policy decisions. Performance figures are design budgets.

| ID | Requirement | Acceptance method |
|---|---|---|
| Q01 | Privacy and authorization | Exercise guest, seeker, unrelated owner, owning business and reviewer access against public and private routes. Assert private contact, signed evidence URLs, private notes and OTPs are absent from public responses, logs, PWA caches and analytics. Test grant, revoke and re-read. |
| Q02 | Integrity under concurrency | With real PostgreSQL, race duplicate applications, approval against suspension, and last-minute submissions against close/expiry. Assert unique rows, valid states and matching audit history. A failed transaction exposes no partial update. |
| Q03 | Response time on a pilot-sized dataset | Seed synthetic data for 200 businesses, 300 live listings and 2,000 seekers plus inactive history. Proposed budget at 20 concurrent clients for 10 minutes is p95 ≤500 ms for discovery API reads and ≤1 second for writes, excluding external-provider delivery. Record query plans, error rate and hardware with results. |
| Q04 | Inclusive mobile experience | Target WCAG 2.2 AA on core journeys. Validate a 320 CSS-pixel viewport, 200% text zoom, visible focus, labeled controls, screen-reader errors and Telugu text with a fluent reviewer. On a representative low-cost Android phone, target p75 Largest Contentful Paint ≤2.5 seconds on an agreed mobile connection; record device and network. |
| Q05 | Reliability and recovery | Proposed pilot target 99.5% monthly availability for browse/apply, measured by synthetic checks and failed valid requests. Before inviting pilot users, restore database and evidence from backups into an isolated environment; proposed RPO ≤24 hours and RTO ≤4 hours. Confirm actual budgets and provider guarantees. |
| Q06 | Operations and change safety | Alert on elevated API errors, notification backlog and overdue moderation. Correlate one listing or application change to actor, time, previous/new state and reason without private content. CI must exercise build, migrations, type checks, integration and core journey tests. Rehearse recovery from a failed release. |
| Q07 | Consent, retention and evidence | Agree purpose, access, retention, deletion and incident response before real data collection. Verify least privilege, identifier redaction, evidence expiry and documented deletion behavior using synthetic records. A previously disclosed contact cannot be recalled from a recipient. |
| Q08 | Resilience on intermittent networks | Previously loaded public content can indicate staleness. Submitting or changing state requires an online response. Losing the connection after a write must allow recovery of its actual result without displaying a false success or creating duplicates. |

## Validation and measurement

During the first two weeks, aim for 50 business interviews and 100 seeker interviews plus consent-based manual introductions. The suggested research spend is ₹5,000–10,000. Ask owners about their last opening, response delays and actual acquisition costs. Ask seekers to compare concrete wage and investment examples and describe the last time they found work. Record anonymized counts, reasons for declining and follow-up outcomes. Founder authorizes outreach, spending and data handling separately.

| Measure | Proposed counting rule |
|---|---|
| North star | Monthly count of distinct applications where both seeker and business independently confirm a real start or concluded business outcome. Attribute once to the month of the later confirmation, in Asia/Kolkata. An acceptance or exchanged phone number alone contributes zero. Break down by type. |
| Supply and demand | Count distinct currently verified businesses with a live listing, all currently verified businesses, live listings and registered seekers separately. Define a live listing by public eligibility at measurement time. |
| Response and match | Median time to first owner decision on submitted applications; show unanswered share alongside it. Match rate uses applications submitted in a stated cohort that reach bilateral confirmation within 30 days divided by all applications in that cohort. Allow the observation window to close. |
| Repeat posting and paid conversion | Among businesses with a published listing, measure the share posting a second distinct listing within 30 days. For a price experiment report paying businesses divided by businesses offered that price, with offer dates. Track expressions of willingness separately. |
| Trust | Track reports per 100 live listings, unresolved count/age and substantiated complaints by type. Review severe cases directly with the designated operator. |

The brief proposes **200 verified businesses, 300 active opportunities, 2,000 seekers, 100 confirmed matches and 20 paying businesses** over 90 days. For review, interpret the 100 as cumulative distinct confirmations over the pilot and also report the monthly north star. Treat all five as targets. The proposed three-month pilot spend is **₹135,000**, excluding founder salary, office and outsourced development. Clarify with the founder whether research spend is included. Use interviews and observed behavior to decide whether to expand, narrow the cluster or revise the proposition.
