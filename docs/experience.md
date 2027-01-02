# Mobile experience plan

**Application tracking workspace.** My applications supports search by captured opportunity title/business, category selection, status selection and selectable status counts. The owner applicant queue searches shared name/skills within its listing. Counts retain the committed search and category, cover all pages and ignore the selected status. Search submission and filter changes reset pagination. Refresh status reloads the first page with filters intact. Receipt return links preserve filters and the current page through router state. Status-count and page actions move focus to the persistent status selector. Clearing filters focuses search. Empty seeker lists link to Explore and filtered failures retain reset/refresh controls. English and Telugu labels are implemented. New automated and browser verification remain deferred.

**Saved opportunity library.** Saved opportunities offers availability and category filters, a matching total and saved dates. Filters cover all pages and reset pagination when changed. Unavailable entries show no listing details and remain removable; selecting Unavailable clears and disables the category selector with an explanation. A saved detail opens without copying private library filters into its URL and offers Back to saved opportunities with the previous filters and page, including when the detail becomes unavailable. Refresh and successful removal reload the first page with filters intact. Removal announces success only after the server acknowledges it. Empty states offer Explore and applicable filter recovery. English and Telugu labels are implemented. New automated and browser coverage remain deferred.

**Owner opportunity workspace.** Manage opportunities offers status and category selectors and selectable status counts. Counts cover the selected category across all pages and statuses, including zero counts. The matching total follows both filters. Changing either filter returns to the first page. A detail round trip keeps filters and pagination. Refresh listings reloads the first page with filters intact. A filtered empty result is distinct from an untouched business with no drafts. Clearing filters remains available when a page cannot load. English and Telugu controls are implemented. New automated coverage and runtime verification remain deferred.

**Business opportunity sections.** Public profiles separate jobs, partnerships and franchises with live category counts, newest-first cards and independent Load more controls. Category links jump to the relevant heading. An empty section names the missing opportunity type and links to that category in Explore. Each section has its own loading, error and retry state. Counts stay absent until their request succeeds, and the combined total appears only when all three requests succeed. Cards opened from a profile offer Back to business, returning focus and scroll to their category after the sections load. Returning reloads the first page of each section. English and Telugu labels are available. New automated coverage and runtime checks are deferred for this product build.

**Notification inbox.** The signed-in header includes a bell with an unread badge and a localized accessible label. The updates screen offers All updates, Unread only, Refresh status and Mark all as read. Reading an item in the unread view removes it from that view and refreshes the count. Success appears only after the API acknowledges a write. A failed request leaves a recovery message and a refresh action. No unread count is shown when its request fails.

**Session 8.8 · Interrupted submissions (Q08).** HTTP 408 responses now follow the same receipt lookup as connection loss and server errors. While the result is uncertain, the send action is replaced by Check submission. If that read also fails, Try again reloads the preview. Neither action repeats the write. An existing receipt offers Track application. A preview without a receipt allows a new explicit confirmation. The uncertainty state stores no translated text, so changing languages updates the message immediately. Playwright tests a committed write with a lost reply, a request that never reaches Spring, repeated failed receipt reads, and recovery in a 320-pixel viewport. Tests count POST requests and verify one receipt and one submitted history event. No database or API contract change is needed.

**Session 8.4 · Keyboard navigation and reflow (Q04).** The first Tab reveals a localized skip link. Opening a new route moves focus to the main region. Searching or changing locality preserves the active control. The results heading announces the total. In the filter dialog, a missing pay period or reversed amount range moves focus to the field with its error description. Escape and applying filters return to the trigger. The two amounts stack when text grows or space is tight.

**Sign-in and profile corrections.** The demo sign-in field asks for the last two digits. The editable portion can move below the fixed prefix as text grows. The code field regains focus after opening the local inbox. Validation connects the message to the first invalid input. Changing languages also updates the displayed field error without clearing the draft. A profile conflict still requires an explicit reload.

**Business registration and review.** The profile form directs owners to the first empty field, including entries made of spaces. The description keeps its writing guidance alongside the error. On narrow screens the reviewer links and statistics stack when the enlarged text needs more room.

Playwright checks English and Telugu discovery, filters, listing details, sign-in and profile corrections at 320 CSS pixels with the root font size doubled. The same layout checks run on the Telugu business form and reviewer dashboard. Tests cover focus, clipping and selected touch targets. Axe runs the automated WCAG 2.2 A and AA checks on those states. Keep the manual screen-reader, fluent Telugu and low-cost Android checks below open until tested with people and devices.

**Session 8.3 · First visit.** The initial page loads discovery, language and session controls. The first visit to a listing or business loads detail actions, while sign-in and private screens load their own route group. That saves initial bytes at the cost of a download on first navigation. The header stays available. If the new code cannot load, show a localized alert and let the visitor reload the same URL. Never repeat a form submission.

With the locked dependencies, the entry script changed from 414,992 to 301,801 bytes (124,156 to 96,079 with Node 24 default gzip). These figures exclude fonts, styles and later route downloads. Q04 still needs on-device testing.

**Session 8.2 · Application recovery (Q08).** If an application decision, phone permission or outcome confirmation loses its response, replace the old controls with a fresh read of the private receipt. Explain the interruption in the selected language. A stale version gets a separate message about the concurrent change. Show the returned status, history, sharing state and confirmation only. If the lookup fails, offer a read-only retry after reconnection. Require explicit confirmation for any subsequent write.

**Session 7.2.** Use the main selector for one area or toggle areas in the results to combine them. Each area shows the number of opportunities matching the other filters. All localities resets only the area selection. The total covers every matching page. Language, employment and money filters can be removed individually. Clearing a wage range clears its period too.

**Session 7.1.** A keyword search exposes Newest first and Best match in both languages. A category change or detail round trip keeps the committed order. Clearing the keywords restores newest order. Business profiles still show the newest listings first.

**Session 6.3.** Admin dashboard → User accounts filters by status and exact account ID. The ID is available on the user’s own profile. A reviewer checks the full ID, chooses the reason, confirms the consequences and sees the new status and account history. Decision history supports an exact audit reference. A resolved report links directly to its related decisions.

**Session 6.2.** Report a concern is available on public details and applicant receipts. Guests return to the form after sign-in. My reports shows the reference and finding without private review notes. An independent reviewer opens Reports from the dashboard, reads the case and earlier decisions, inspects the target and confirms the effect of any action. The owner explanation is separate from the private decision.

**Session 6.1.** An administrator opens My profile → Admin dashboard, selects a month, locality and category, and follows the outstanding counts into either review queue. The month controls activity only. Empty cohorts and incomplete observation windows are labelled separately.

**Session 5.4.** Accepted application details offer an unchecked confirmation appropriate to the category. The first participant sees a pending state. The second confirmation makes the dated result visible to both on refresh. Participants can leave the confirmation blank.

**Session 5.3.** Phone sharing starts off. An explicit review names the business and number, describes the purpose and explains the limits of revocation. The checkbox starts empty. An eligible owner requests a fresh disclosure with Show phone number. Hiding the tab or waiting 30 seconds clears the display. A denied request offers a refresh. Review the English and Telugu notices with participants and advisers before any real pilot.

**Session 5.2.** Job and business interest actions open an explicit review of shareable fields. A receipt links to tracking. My profile contains My applications and Application updates. Owners reach View applicants through the managed opportunity. The queue filters by status. Decisions require confirmation, and stale forms prompt a reload. Times use Asia/Kolkata.

**Session 5.1.** A guest who chooses Sign in to save returns to the same listing with search filters intact. Saving requires a separate tap. The Saved opportunities page under My profile supports removal even after the listing is hidden.

**Session 4 UI.** Open a business to manage its opportunities. Saved drafts show a private preview with missing terms marked. Select a category before the first save. Owners can review and correct feedback. A separate reviewer queue shows submitted listings and a reason field. The authorization sample stays in the protected review screen. English and Telugu labels use the owner’s original text for the listing.

**Session 3 UI.** From My profile, open My businesses to register, edit and submit a fictional business. Public fields and private evidence have separate sections. The owner sees a request ID while review is pending, then a history of decisions and feedback. The independent demo reviewer opens Verification requests, inspects the generated sample in place and gives a reason before deciding. Use separate browser sessions for owner and reviewer. The [walkthrough](../README.md#session-3--business-onboarding-and-verification) covers both roles.

**Session 2 UI.** Sign in from Explore or a detail page. The local test inbox shows a code once, with a fresh-code option. The profile form keeps inputs on ordinary validation errors, restores preferences on login and asks for an explicit reload after a conflicting save. The return link preserves the originating search. Explore opportunities opens the saved locality. Sign-out returns to the sign-in screen and clears the account view in other open tabs. Only use fictional details in this shared demo.

**Session 1 UI.** Explore uses a responsive card grid, manual locality selection, language selection and a filter dialog. Changing category keeps the search and locality and resets dependent terms. The application labels samples and explains simulated verification on details. The business page groups active offers by type, newest first within each section. Filters survive a detail round trip. A failed read can be retried, empty results offer a reset and unavailable deep links return to Explore. Later sessions add marketplace actions and the product continuation above adds grouped business sections. Telugu copy still needs fluent review.

**Review draft · first pilot.** The brief calls for a shared business profile, local discovery, three kinds of opportunity, and Telugu and English. The navigation, labels, layouts and test thresholds below are proposals. KPHB and all businesses, amounts and hours in the sketches are illustrative. Use fictional listings and synthetic verification records in design sessions.

## Navigation and entry

Open on **Explore** with a visible locality selector and language control. Allow manual locality selection on every device. A guest can browse listings and public business profiles from a shared link. On Apply, Express interest or Save, explain why sign-in is needed. After sign-in, restore the listing, language and intended action for confirmation. A signed-in seeker can set skills, interests and an optional investment budget in Profile.

| Workspace | Primary destinations | Typical journey |
| --- | --- | --- |
| Seeker | Explore, Saved, Applications, Profile | Pick locality → choose opportunity type → read terms and business profile → apply or express interest → track response |
| Owner | Business, Listings, Applicants | Create one business profile → request verification → prepare listing → submit for review → manage applicants and close listing |
| Reviewer | Verification, Listings, Reports, Outcomes | Open a queue → inspect evidence, terms or report → record decision and reason → check updated status and history |

A person with both seeker and owner access switches workspace through Profile. Label the active business on every owner action. Review tools require staff access. On small screens each queue opens a full-page detail view with a return link that preserves filters. Desktop can use a list and detail pane side by side.

## First slice in three screens

Reading order goes top to bottom in each mobile view. The job detail, application review and status screens sit directly after discovery. The owner and reviewer flows below supply the listing shown here.

```text
Explore                    Job detail                 My application
KPHB ▾       తెలుగు        Cafe assistant             Cafe assistant
Jobs | Partners |          Job · Part-time            Sample Cafe · KPHB
Franchises                 Sample Cafe · Verified     Submitted · 14 Nov
                           View business profile
Search jobs [          ]                              Contact sharing · Off
Filters (1)   Clear        ₹6,000–8,000 / month       Manage sharing
                           4 pm–8 pm · Mon–Sat
Cafe assistant             Duties and skills          Status history
Sample Cafe · KPHB         Closes 25 Nov              Withdraw application
₹6,000–8,000 / month
Part-time                  [Review application]
View job       Save        Save         Report
```

On application review, show exactly which profile fields the business receives. Submit returns a receipt linked to Applications. After submission, offer a separate, initially off contact permission naming the receiving business, phone number and purpose. The seeker can grant or revoke it in Applications. Before granting, explain that the business may already have copied a number once viewed. The owner sees a contact action only while permission and access remain valid. Recheck on every reveal. Keep phone numbers out of public cards, lists, notifications, analytics and cached screens.

## Listing detail and composition

| Type and action | Fields visible before the primary action | Owner form and safeguards |
| --- | --- | --- |
| Job · **Apply for job** | Employment type, pay range and period, hours, skills, duties and locality | Choose full-time, part-time or daily wage. Ask for pay and period together. Explain the zero application fee and candidate-deposit rule. |
| Working partnership · **Express interest** | Work expected, capital expected, proposed ownership or profit-sharing terms, business profile | Ask about responsibilities and capital separately. Explicitly show zero when no capital is required. Describe a proposed share as a term for discussion. |
| Franchise · **Express interest** | Investment range, offering title including the brand, description of operating expectations and a public authorization summary | Collect the authorization basis for review. Publish only the public summary. Explain that EB facilitates introductions and the parties must assess terms before proceeding. |

Every detail screen shows the type in text, expiry, business profile, Save and Report. Changing type in discovery changes the range filter label and unit. A monthly wage and a one-time investment occupy distinct fields. When switching type, clear incompatible filters and retain locality. A business profile groups its live opportunities by type under one name and locality. A verification badge opens a short explanation of the evidence review and its limited scope. It must never imply guaranteed returns, a guaranteed placement or paid endorsement.

## Operational screens and states

- **Business and verification.** Separate “Visible on profile” fields from “Private review evidence.” Before upload, show purpose, reviewer access and approved file constraints. Provide a receipt, pending state, review result and next action. Rejected owners can read the reason and resubmit permitted corrections. Suspended owners see the decision and publication restrictions. Keep document previews inside the authorized review view.
- **Compose and moderate.** Start a draft from the business workspace, select type, complete common and type-specific fields, preview the public page, then submit. Show the distinction between a saved draft, pending review and a published listing. Returned drafts carry a revision reason. A reviewer compares terms with the business record, approves or returns for changes, and records a reason. Only eligible verified businesses appear with live listings. Closed or expired shared links show unavailability and prevent new applications.
- **Applicant desk.** Group applicants by listing and status. Identify the seeker using shareable profile fields. Provide eligible shortlist, accept and reject actions with a confirmation naming the applicant and listing. A withdrawn application becomes read-only. On stale state or duplicate submission, show the latest record and offer any remaining valid actions.
- **Outcomes.** On an accepted application, ask each party independently whether work started or the business arrangement began. Show “Awaiting confirmation” while one response is outstanding. Count one outcome after both confirm the same application. If either party cannot confirm, leave the outcome unconfirmed. If the terms appear misleading, either party can report the listing for reviewer follow-up.
- **Reports.** Open Report from a listing or its business profile, identify the subject, choose a reason such as a requested deposit or misleading investment terms, and allow a short explanation. Show a receipt. The reviewer sees the public item and the report in context, records a reasoned disposition and can close a fraudulent listing or suspend the business. Restrict reporter identity to authorized staff.
- **Recovery.** A first-time empty Saved screen links back to Explore. Empty search shows active filters and offers to clear them or change locality. Preserve non-sensitive form entries on validation errors and point to the first invalid field. When offline, label unavailable actions and allow retry after reconnection. A timeout during submission triggers a status lookup before retry. Only show success after the server acknowledges the action.

## Language, access and usability checks

Use **English / తెలుగు** wherever users enter the service, including deep links. Persist the selection independently of locality. Localize navigation, validation, trust explanations, dates, currency and pay periods. Keep owner-entered text in its original language and identify that language when known. Test common locality names in both scripts. Have native Telugu speakers review financial, consent and reporting language in context. Allow wrapping, text expansion and system font scaling.

Design for WCAG 2.2 AA, including visible focus, keyboard operation, labeled controls, readable contrast, a logical heading order and status announcements. Design primary touch targets at least 44 × 44 CSS pixels. At 320 CSS pixels and 200% text zoom, verify the primary action is reachable and sticky controls do not cover content. Use text with every status color. On lower-cost Android devices, test a slow connection, interrupted sign-in, interrupted upload and a stale listing opened from a saved link.

**Proposed prototype exit check.** Test with five seekers, five owners and two reviewers, covering both language preferences. Use fictional businesses and demo contact details. Record completion without help, points of hesitation, misread terms and any unexpected disclosure.

| Task | Proposed acceptance signal |
| --- | --- |
| Find a local part-time job and compare it to a franchise | At least four of five seekers correctly identify monthly pay versus upfront investment. |
| Apply, find status and revoke sharing | At least four of five complete the flow unaided. All can identify who would receive the number before granting access. |
| Prepare a listing and address a review request | At least four of five owners find the required corrections and distinguish pending from public. |
| Review a verification request and a reported deposit demand | Both reviewers locate the correct record and record a reason. Public views disclose zero private evidence or contacts. |
| Record a start after acceptance | A single participant confirmation leaves the outcome pending. A second matching confirmation produces one confirmed outcome. |

Resolve misunderstandings that could expose contacts or confuse capital with wages before widening the pilot. Save findings, revised wording and retest results with the affected requirements. Finalize branding, pilot locality and privacy notices after founder and specialist review.
