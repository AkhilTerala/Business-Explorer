# EB — Explore Business

**Product build · Application tracking workspace · 2 January 2027** · The broader foundation draft of 18 November 2026 remains under founder review.

EB is a hyperlocal marketplace for finding work, joining a business as a working partner and discovering franchises. A single verified business can publish several kinds of opportunity. The proposed pilot starts by proving that local introductions result in people starting work or entering a business arrangement.

## Session 1 · Opportunity Discovery

Public browsing is implemented with fictional Hyderabad listings. Find a job, working partnership or franchise, compare terms, open its detail and follow the business to its other listings. Try **cafe**, **shift**, or **సహాయకుడు**. Verification is simulated. Reporting is available in Session 6. Real verification remains future work.

**Business opportunity sections.** Open a listing and select **View business profile**. Jobs, partnerships and franchises have separate counts, newest-first lists and independent **Load more** controls. Category links jump to each section. A category with no active listings offers a link to explore that category across businesses. Open a listing from a section and select **Back to business** to return to that section. The original Explore filters remain available through **Back to explore**. Section lists reload on return, starting with their first page.

This update uses the existing public discovery API and requires no database migration. Rebuild the frontend with `npm --prefix apps/web run build`. New automated coverage and runtime verification for this update are deferred while product building takes priority.

## Session 2 · Authentication and user management

Select **Sign in**, choose two digits, then **Get code** and **Open test inbox**. Enter the six digits and select **Verify and continue**. The first verification creates a seeker profile. Save a fictional name, preferred language and locality, interests, skills, experience and an optional investment ceiling. Use **Explore opportunities** to apply the locality, or return to your original search. Open **My profile** to sign out. Signing in with the same digits restores the saved profile.

**Local demo only.** All 100 fictional numbers are shared test identities. Anyone using the same digits in this environment can access the corresponding profile. Never enter personal information. No SMS is sent. Outside the isolated `local` profile, sign-in stays unavailable until a provider is configured. The local profile reserves **98** for a shared demo reviewer and **97** for the original sample businesses. Use separate numbers for your own fictional owner and seeker.

## Session 3 · Business onboarding and verification

1. Sign in with a fictional identity such as **21**. Open **My profile → My businesses → Register a business**. Provide fictional public details and choose **Create profile**.
2. Choose **Send for review**. The local client attaches one generated registration sample. Keep the owner browser open. No real document is needed or accepted.
3. Open a private window or a different browser with separate cookies. Sign in as **98** through the same test inbox flow. Open **My profile → Verification requests**, select the new business, then **Inspect sample registration**. Compare the IDs and enter an owner-visible reason. Select **Request changes** to test corrections or **Approve** to publish the profile.
4. In the owner window select **Refresh status**. Read the review history. Edit and resubmit after a rejection. Following approval, **View public profile** opens the same public business page visitors see. Editing an approved profile hides it until a new approval.

The local database automatically gets the demo reviewer on startup, including when upgrading a Session 2 demo that already used 98. Anyone with access to this local app can sign in to that test account. Never expose the local profile publicly or share this database with a production deployment. Review history, evidence, and decisions here are synthetic.

## Session 4 · Opportunity management

**Owner opportunity workspace.** Under **My profile → My businesses**, open a business and scroll to **Manage opportunities**. Filter by status and category, or select a status count. Counts cover every listing in the selected category. Filters apply across all pages, including expired listings before scheduled cleanup. Open a listing and use **Manage opportunities** to return with the filters and page preserved. **Refresh listings** reloads counts and returns to the first page with filters intact. Empty and failed reads provide recovery controls. This update needs both frontend and API rebuilds, with no database migration. Frontend compilation and API packaging passed; new automated coverage and runtime verification remain deferred.

**4.1 · Drafts.** In **My profile → My businesses**, open a fictional business and choose **New opportunity**. Pick a job, partnership or franchise. Enter a title and description, check the locality, language and closing date, then save. The private preview shows missing terms. Edit, save and reload to check that changes persist. A business can prepare drafts before verification. Business and category cannot change after creation. Public search excludes drafts.

**4.2 · Review and publication.** Complete the terms for a verified business. For a franchise, choose **Attach sample authorization**. Select **Submit for review**. Open a separate browser session as 98 and select **My profile → Listing reviews**. Review the terms and inspect any private sample. Enter a reason and choose **Return to draft** or **Publish**. The owner can use **Refresh status** to see feedback or open the live opportunity. A returned franchise needs a new sample on resubmission. Search for the approved title on the home page.

**4.3 · Closure and expiry.** Open a published opportunity under **My businesses** or select **Published** in the reviewer’s **Listing reviews**. Choose **Close opportunity**, supply a reason and confirm. Check the original public link and search results. The offer disappears immediately. Closure is permanent and the owner retains the reason. An expired opportunity also disappears immediately. The scheduled worker records expiry within a later batch.

For each checkpoint, pull from main and rebuild and restart the API with the same local secrets. Flyway applies V5, V6 and V7 in order. Avoid running older application versions against newer schemas.

## Session 5 · Applications and candidate tracking

**Application tracking workspace.** Open **My profile → My applications** to search by opportunity title or business and filter by category and status. Owners open **Manage opportunity → View applicants** to search shared applicant names and skills within a listing. Select a status count to filter. Counts cover all matching pages and keep the committed search/category. Open a receipt and use My applications or Applicants to return to the same filters and page. Refresh status returns to the first page with filters intact. Rebuild both frontend and API for this update; no database migration is needed. Build checks accompany the change, while new automated coverage and runtime verification remain deferred.

**5.1 · Saved opportunities.** Open a listing under Explore and select **Sign in to save**. Use a synthetic identity. Confirm **Save opportunity** after returning to the listing. Reopen **My profile → Saved opportunities** after signing out and back in. An unavailable item can still be removed. Saving does not submit an application.

**Saved opportunity library.** On Saved opportunities, filter by availability and category, see the total across all matching pages, and use Refresh saved to reload the first page. Selecting Unavailable clears and disables category because hidden listings have no public category details. Open a saved listing and select Back to saved opportunities to restore the filters and page. Saved filters stay out of the public detail URL. Cards include the saved date, and removal refreshes the first page with filters intact after the server confirms success. Empty collections link to Explore. Rebuild both frontend and API for this update; no database migration is needed. Build checks accompany the change, while new automated coverage and runtime verification remain deferred.

**5.2 · Applications, applicants and updates.** In a new session use a fictional seeker such as **22**, enter a sample name and skills in My profile and open Café Shift Supervisor. Choose **Apply for job** and review the details before confirming. Partnership and franchise listings use **Express interest**. Return through **My profile → My applications**. The shared demo owner can read the displayed name and skills. Use fictional details only.

In a separate browser sign in as **97** and open **My businesses → Copper Cup Café → Café Shift Supervisor → View applicants**. Choose the applicant, shortlist and confirm. The seeker can check **Application updates** or refresh the receipt. Try withdrawal before acceptance, or accept from the owner side. A withdrawal or rejection is final. A new application requires a different listing or identity. To test closing a listing, use a business you created so the original 12 fixtures remain intact.

**5.3 · Phone sharing.** On a submitted application choose **Review phone sharing**. Check the business, fictional number and purpose. Check the box and confirm to grant access for this application only. In the owner window choose **Refresh status → Show phone number**. Hide it. In the seeker window reopen the permission and select **Stop sharing**. Another owner request must fail, even from a page opened before revocation. The app cannot recall a copied number. No message or call is sent.

**5.4 · Confirmed outcomes.** For a fictional accepted application, choose the statement confirming a start or arrangement and select **Confirm outcome**. The first participant sees a pending confirmation. Confirm independently in the other window and refresh the first. Both participants see a single dated outcome. Try this after closing a listing you created. Keep all examples fictional.

Rebuild and restart the API using the same two secrets after pulling each checkpoint. Flyway adds V8 through V11 on startup.

**Notification inbox.** Signed-in users can open application updates from the bell in the header. Its badge shows the unread count, capped visually at 99+. Use All updates or Unread only, mark an individual update as read, or select Mark all as read. The count refreshes after changes, on navigation and reconnection, and once a minute while the tab is visible. Both languages are supported. Flyway applies V16 automatically on API startup.

## Session 6 · Administration

**6.1 · Admin dashboard.** Start the updated API with the same database and identity key. Flyway applies V12. Sign in as **98** and open **My profile → Admin dashboard**. Filter by month, locality and opportunity type. Confirmed outcomes appear in the month of the second confirmation in India. Current supply and outstanding reviews remain current when the month changes. Select either queue to act on a request.

**6.2 · Reports and enforcement.** V13 adds private reports and suspension reasons. Sign in with a fictional seeker, open a listing or business and choose **Report a concern**. Use **My profile → My reports** to check its status. In a separate browser session sign in as **98**, open **Admin dashboard → Reports** and review the case. To leave the sample supply intact, use a listing you created for enforcement tests. Closure is permanent and suspension hides every listing for that business. No reinstatement flow is enabled.

**6.3 · Account access and decision history.** V14 adds access-change timestamps and audit reason codes. Open a separate session as a fictional user and copy the account ID from **My profile**. As **98**, select **Admin dashboard → User accounts**, search that ID, review the consequences and choose a reason. Suspending signs the account out on all devices. After **Restore access**, request a fresh test code. Account actions leave business verification and listings unchanged. Staff accounts cannot be changed here. Open **Decision history** to check a decision or follow a resolved report’s audit reference to see related actions.

## Session 7 · Search and locality discovery

**7.1 · Keyword search.** With the local samples, search for **baris**. Newest first shows Café Shift Supervisor because the role calls for barista training. Choose **Best match** to see Part-time Barista first. Try **crust hyg** to combine a business with a skill, or **సహాయ** to find a Telugu title. The selected order travels with a shared search link.

**7.2 · Compare localities.** Choose **Miyapur** in the search box and search **baris**. The area buttons show how many matches are in each locality. Select **KPHB** to include its two matches, or choose **All localities** to drop the area filter. Use the top selector for a single area. Multiple selections survive sharing, filtering and opening a listing. Remove a pay or investment filter with its × button.

## Session 8 · Release checks

**8.1 · Separate demo data from other environments.** Only the standalone `local` profile can install sample listings, the fictional reviewer and demo evidence. Startup checks the migration locations and existing Flyway history before applying migrations. Disabled Flyway, mixed local profiles and switching an initialized schema between modes stop startup.

If a database mode check fails, verify your Spring profile, database URL and Docker project. Restore the matching settings or use a separate empty database. Keep the original volume and migration history intact. The [local setup](#run-locally) commands still work with an existing demo database.

**Browser protections.** The production build limits resources and connections to the same origin. Vite and Spring send privacy and framing headers. The [deployment notes](docs/architecture.md) explain which headers the static host must supply. Remote hosting, TLS configuration and real providers still require separate verification.

**8.2 · Concurrent decisions and deadlines.** A moderator who reaches the deadline while publishing gets a conflict. The listing remains pending for correction. Opening an application receipt shows the status, history, sharing permission and outcome from one database snapshot. The application and listing tests use temporary PostgreSQL schemas to check simultaneous decisions, delayed submissions and failed writes. No migration or configuration change is needed.

**Interrupted changes.** If a response is lost while shortlisting, accepting, rejecting, withdrawing, changing phone sharing or confirming an outcome, EB looks up the application. Review the current details before acting again. If that lookup also fails, reconnect and choose **Try again**. This button only reads the receipt.

To test conflicting decisions, use separate browser profiles for a seeker and the demo owner. Apply to a sample job and shortlist the application. Leave the owner's receipt open, withdraw as the seeker and then attempt to accept in the owner's old tab. The owner should see the withdrawal with no acceptance in the history.

**8.3 · Measure discovery performance.** From the repository root, use the prerequisites below and run the following commands.

```bash
bash infra/verify-api.sh
bash infra/benchmark.sh 30
bash infra/benchmark.sh
```

The first command tests and packages the API. The second is a short check. The last starts a full ten-minute run with 20 signed-in clients. Each run starts its own local API and temporary PostgreSQL database on free loopback ports. The script generates a disposable password and identity key. It ignores your local settings and removes its own database on exit. Use fictional data only.

For a comparable hosted run, open **Actions → Pilot performance check → Run workflow** on GitHub. The workflow runs on demand. It reports hardware, individual routes, combined read and write latencies, request counts, throughput and errors. Check `withinBudget` on the full run. A successful process means the workload completed without request errors. See the [measurement notes](docs/architecture.md) for scope and limits.

**8.4 · Mobile accessibility.** Press Tab on Explore, follow the skip link, search and open Filters with the keyboard. For a job, enter pay without a period. The form focuses the missing period and describes the problem there. Correct it, apply the filters and press Tab to continue. Try switching to Telugu and doubling the browser text size. On Register a business, leave one field blank and submit. The form should focus that field and keep your other entries when you change language. The [mobile experience notes](docs/experience.md) cover automated checks and remaining device tests.

**8.8 · Submission recovery.** A timeout during Apply or Express interest checks for an existing receipt before offering another submission. If receipt checks also fail, reconnect and use Check submission or Try again. Those controls only read the latest result. A fresh preview without a receipt allows a new explicit confirmation. Switching languages translates the uncertainty message. The browser suite tests these cases against the real API with fictional accounts.

### Run locally

**7.3 · Persistent local configuration.** Use Bash on macOS or Linux, Node 24, npm, JDK 21, Maven 3.9 and a running Docker engine with Compose v2. Run commands from the repository root. Use fictional data only. Stop manually started EB web and API processes first.

Choose **one** setup command for this checkout.

| Situation | Command |
| --- | --- |
| First installation | `bash infra/setup-local.sh` |
| Keep the original `eb-local` Compose database | `bash infra/setup-local.sh --existing` |
| Lost the old key or want separate sample data | `bash infra/setup-local.sh --fresh` |

Existing mode needs the original `EB_DB_PASSWORD` and `EB_IDENTITY_KEY`. It uses exported values or prompts privately for missing ones and detects the original container’s published port. Only use it with the original local demo database. If an existing reviewer’s key does not match, local startup stops before seeding demo accounts. Restore the original key to regain access.

Fresh mode generates a password and 32-byte Base64 identity key for a distinct Compose project. It leaves all older volumes intact and cannot recover old accounts. Setup prefers ports 5433 (database), 8090 (API) and 3000 (web) and checks for free alternatives. Inspect [.env.example](.env.example) for the supported names. Keep values unquoted on separate lines.

Back up the private, Git-ignored `.env.local` in a secure location. Never paste or commit it. Repeating setup preserves it. To switch databases, first stop EB and move that file to a secure backup outside the repository, then choose another setup mode. Restore the corresponding file to switch back.

#### Start and stop EB

After setup, run this from the repository root, including after a restart or a Git pull.

```bash
bash infra/start-local.sh
```

Keep this terminal open. Follow the **EB is ready** URL printed after Spring and the Vite proxy both return locality data. The default is [http://127.0.0.1:3000](http://127.0.0.1:3000). The launcher binds the API and web server to loopback, starts the selected database, packages a missing or outdated API JAR and installs missing or outdated web dependencies. Startup packaging skips tests. Use **Verify** below for full checks.

Press **Ctrl+C** in the launcher terminal or run this in a second terminal from the same checkout.

```bash
bash infra/stop-local.sh
```

Shutdown leaves the database volume and configuration in place. A database already running before launch stays running. A second start cannot take over the first launcher. If a crash leaves a stale `.eb-local.sock`, first confirm the launcher and its services have exited, then move the stale socket aside. If a port becomes busy, stop the conflicting service or change the API or web port in `.env.local`. Keep the database port consistent with Docker’s published port.

#### Back up and check recovery

With the local database running, use Node 24 and Docker from the repository root. Choose a new directory for every backup. The default ignored backup directory is suitable for a local drill. Keep a secure copy outside this computer for recovery from machine loss.

```bash
mkdir -p backups
node infra/recovery.mjs backup backups/first-drill
node infra/recovery.mjs check backups/first-drill
```

The check creates and removes an isolated PostgreSQL container. It reports restored table counts, evidence integrity, backup age and elapsed seconds. It leaves the running database untouched. A repeated backup to the same directory fails. A failed dump has no completion manifest. The archive contains private data and is unencrypted. Preserve the original identity key separately. Only check trusted archives. See [recovery design and remaining pilot requirements](docs/architecture.md#session-85--local-backup-and-recovery).

Run the recovery regression tests against the running local setup with `node --test infra/recovery.test.mjs`. CI runs the same tests after creating fictional evidence through the browser journeys.

#### Exercise application recovery

After packaging the API with `bash infra/verify-api.sh`, run the following with Java 21, Node 24 and Docker.

```bash
node infra/recovery-app.mjs
```

The drill creates fictional data through the API, backs it up, removes the temporary source database, and starts the packaged API against a restored copy with the same temporary identity key. It verifies discovery, sign-in to the original account, profile and saved listings, business review state, authorized evidence retrieval, denial to a non-reviewer, and a new profile update. The final JSON reports each check and the elapsed restoration and application check time.

Both databases use new temporary storage and randomly assigned loopback ports. The drill ignores local credentials and does not use your development database. It removes its APIs, databases and temporary backup on completion or failure. A forced process kill or host crash can leave resources named `eb-recovery-*` for inspection and cleanup. This is a synthetic application recovery rehearsal. Production key retrieval, external providers, off-device backups and traffic cutover still need deployment testing.

#### Check service availability

With EB running, give the checker the origin printed by the launcher. Substitute its actual port if different.

```bash
node infra/check-service.mjs http://127.0.0.1:3000
```

The command checks API liveness, database readiness and public discovery. It prints JSON timings and outcomes, exits with failure when any check fails, and performs no writes. An empty marketplace is valid. Redirects, HTML fallback pages and timed-out requests fail. Each request has a ten-second deadline. Response bodies and credentials are omitted from the report.

The public health endpoints return only UP or DOWN with HTTP 200 or 503 and disable caching. Readiness checks database connectivity. Liveness stays independent of the database. The application recovery drill also stops its restored database and verifies that monitoring detects the outage while the API remains live. External scheduling, alert delivery and monthly availability measurement remain deployment work.

#### Manual startup without the launcher

The following alternative uses the original `eb-local` Compose project. Run it only with its own credentials. The manual commands do not load `.env.local`. For an existing database, restore the original `EB_DB_PASSWORD`, `EB_IDENTITY_KEY` and `EB_DB_PORT` in the shell. For a **new** manual database, generate both secrets once using `openssl rand -hex 24` and `openssl rand -base64 32`, respectively, and store them securely.

```bash
# If the default 5432 is busy, run export EB_DB_PORT=5433 first.
docker compose -f infra/compose.yml up -d --wait
mvn -B -ntp -f apps/api/pom.xml clean verify
SPRING_PROFILES_ACTIVE=local java -jar apps/api/target/eb-api-0.1.0-SNAPSHOT.jar
```

Run `npm --prefix apps/web ci` and `npm --prefix apps/web run dev` from the repository root in another terminal. Vite proxies `/api` to Spring on port 8090. To change ports, set `EB_PORT` for Spring and the matching `EB_API_ORIGIN` for Vite. For an external development database, supply `EB_DB_URL`, `EB_DB_USER` and `EB_DB_PASSWORD`. Use UTF-8 PostgreSQL 17 with schema creation privileges for integration tests. Never use a production database for development or tests.

### Verify

**Build the API in isolation.** From the repository root, use Bash, a full JDK 21, Maven 3.9, OpenSSL and a running local Docker engine. The local launcher and benchmark each use a private copy of the JAR. You can rebuild while they run. Restart the launcher to pick up the new build. If you ran `java -jar` directly from `target`, stop that process before a clean build. Removing a JAR in use can break later requests with class loading errors.

```bash
bash infra/verify-api.sh
```

This is the same command CI uses for the API. It runs `mvn clean verify` with PostgreSQL 17 on a free loopback port. The script generates a password for this run and stops its temporary container on exit. It leaves the Compose database and your shell settings alone. The resulting JAR is in `apps/api/target`. After verification, follow **Run locally** to use your saved settings.

**Diagnose startup failures.** If Maven reports `ApplicationContext failure threshold (1) exceeded` or a `JdbcTemplate` error during cleanup, read the first failure before running another clean build. For a discovery test failure, inspect the report from the repository root.

```bash
grep -m 8 'Caused by:' apps/api/target/surefire-reports/in.eb.discovery.DiscoveryTest.txt
```

For connection errors, compare `docker compose -f infra/compose.yml port db 5432` with `EB_DB_PORT` in the terminal running Maven. A supplied `EB_DB_URL` overrides that port. For authentication errors, restore the original `EB_DB_PASSWORD` for the existing volume. Generating a new value does not update the stored password.

**Use an existing development database.** The direct Maven command in **Run locally** uses your configured PostgreSQL instance. Both build methods include the unit and HTTP integration tests. The integration tests create and remove only their own randomly named schema.

**Run browser and API contract tests.** Start the launcher with fresh fixtures. In a second terminal, set `EB_TEST_WEB_PORT` to the printed web port. For manual API-only startup, omit that variable so Playwright starts Vite itself.

```bash
export EB_TEST_WEB_PORT=3000
cd apps/web
npm run build
npx playwright install chromium
npm test
```

The release test opens the built app on a temporary loopback port and checks first-party assets, listing navigation and browser policy violations. It requires a current build. CI builds before testing.

The identity and owner tests use demo suffixes 85–96 by default. The applicant tests use 97 and the three reviewer tests use 98. Run the suite on a fresh database or wait ten minutes between full runs. Changing EB_TEST_SUFFIX rotates ordinary fixture identities only. The reviewer and owner suffixes stay fixed. Each identity permits three code requests per ten minutes, including reviewer 98. Wait for the limit to reset if needed. Keep the test database separate from any personal workspace.

With a compatible installed Chromium, skip the browser installation and set `CHROMIUM_PATH` to its executable. The GitHub Actions workflow runs these checks on a fresh database. Playwright uses six items per page and expects twelve live fixtures. Their deadlines are relative to first migration. After they expire, use a new Compose project name with `docker compose -p eb-fresh -f infra/compose.yml up -d --wait` and an unused `EB_DB_PORT` to get fresh fixtures without deleting old data.

For manual startup, stop the web and API processes with Ctrl+C and run `docker compose -f infra/compose.yml stop` to keep the local database. Flyway migrates forward on startup. The default profile omits the sample script and local inbox. The frontend preview can restart on wake. Restart PostgreSQL and the API with the same local secrets if needed. Keep separate databases for sample and non-sample profiles. Back up existing data before upgrades. If a migration fails, stop startup, inspect Flyway history, and restore the backup to an isolated database before retrying. Never edit an applied migration.

## Foundation documents

| Document | Use it to review |
|---|---|
| [Product requirements](docs/product.md) | Participants, business hypotheses, MVP boundaries, functional requirements F01–F13, non-functional requirements Q01–Q08 and counting rules |
| [Architecture and application structure](docs/architecture.md) | System boundaries, request paths, module responsibilities, local setup design and proposed source tree |
| [PostgreSQL data model](docs/data-model.md) | Entities, relationships, constraints, privacy boundaries and transaction rules |
| [HTTP API contract](docs/api.md) | Request and response shapes, authorization, transitions, validation and failure handling |
| [Mobile experience](docs/experience.md) | Bilingual journeys, low-fidelity screens, moderation and accessibility checks |
| [Phased roadmap](docs/roadmap.md) | Market validation, dependency-ordered engineering slices, acceptance criteria and ongoing documentation |
| [Original project brief](docs/source/EB_PROJECT_BRIEF.md) | The supplied handoff, preserved for provenance |

## Foundation review

**Original job-loop demonstration, now spanning sessions 2–6.** A cafe owner creates a business, a reviewer verifies its evidence, and the owner submits a part-time job with hours and a pay period. After moderation, a seeker finds the job by locality, applies once and sees a receipt. Use a fictional business and synthetic evidence. Complete this loop before expanding the applicant desk or adding the other listing forms.

| Decision area | Current basis | Decision owner and point of review |
|---|---|---|
| Product and stack | Founder direction supports three MVP categories, a single business identity, free seeker discovery/applications and introductions only. The requested stack is React, TypeScript, Java, Spring Boot and PostgreSQL. | Retain these as the baseline across documents. |
| Architecture | The brief proposes a PWA and modular monolith. This draft proposes one API origin, cookie sessions, type-specific details and a PostgreSQL-backed discovery path. | Technical lead and founder at foundation review. Record exact supported runtime/library versions before the first implementation. |
| Participation and authority | Proposed baseline permits public browsing, one person's seeker and owner roles, owner-only business management, separate reviewer access and human review of verification and listings. | Founder and operations lead confirm who may represent a business and who may approve or suspend it before phase 1. |
| Trust and privacy | Draft proposes a separate, revocable per-application permission to reveal contact, private evidence and logged moderation. Detailed evidence types, access, review/appeal, retention and deletion periods remain open. | Founder, operations and privacy/legal advisers before processing real participant data. |
| Success | The brief names confirmed livelihood/business outcomes as the north star. This draft counts once per accepted application after independent seeker and business confirmation. | Founder validates follow-up burden, counting window and handling of disputes at foundation review. |
| Market and brand | One Hyderabad cluster, English/Telugu, interview targets, price points and budgets are proposed. The name and commercial model are unvalidated. | Founder selects the cluster, segments and research budget before fieldwork; confirms name availability and commercial terms before launch. |
| Operations and launch | Production hosting, providers, legal entity, operating policies, budget and targets for service and moderation remain open. | Founder and technical lead evaluate providers and costs. Obtain professional legal review of partnership/franchise introductions and employment terms before production launch. |

To review the foundation, start with the product requirements and the mobile journeys. Then follow the same job through architecture, schema and API. Record the decision, date, owner, rationale and affected documents here when resolving an open item. The roadmap defines what each implementation change must document. The [identity decision](docs/decisions/001-local-identity.md) records Session 2 safeguards and the provider boundary.
