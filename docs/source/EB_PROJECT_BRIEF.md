# EB — Explore Business | Codex handoff

## Founder vision
Build a hyperlocal marketplace where people can find work, become self-employed, join an existing business as a working partner or advisor, or discover franchise and business ownership opportunities. Businesses should have a single profile and be able to publish multiple kinds of requirements. The goal is to generate livelihoods and help small businesses grow, not merely to build another job portal.

The original handwritten idea also covers digitizing businesses and startups, enabling business-to-business deals, categorizing businesses, business trends, potential locations, forecasting and financial planning. These are long-term ambitions, not MVP commitments. EB / Explore Business is a working name.

## Proposed business model (unvalidated)
- Pilot in one Hyderabad commercial cluster, e.g. Kukatpally/KPHB/Miyapur; Telugu and English.
- Initial segments: cafes/restaurants, retail, salons, workshops and small businesses.
- Acquire businesses first; manually validate supply and demand through interviews and introductions before investing heavily in development. First two weeks: 50 business interviews, 100 seeker interviews; suggested validation budget INR 5–10k.
- Free discovery/applications for job seekers; limited free business listings. Test business subscriptions (INR 499/month), promotion (INR 99–299), later assisted hiring and franchise lead fees. No job application fees or investment custody.
- North star: confirmed livelihood/business outcomes per month. Track active verified businesses, listings, response time, match rate, repeat posting, paid conversion and complaints.
- Proposed 90-day targets (not forecasts): 200 verified businesses, 300 active opportunities, 2,000 seekers, 100 confirmed matches, 20 paying businesses. Proposed 3-month pilot spend INR 135,000, excluding founder salary, office and outsourced development.

## Product roadmap
MVP: local employment (full-time, part-time, daily wage), working partnerships, and franchise discovery. Future: independent services/advisory, business ideas and setup guides, dealerships/distributorships, business sales and equipment exchange, B2B suppliers, geographic/business intelligence and calculators. Do not imply forecasts or guaranteed returns; require reliable data before analytics recommendations.

### MVP workflows
- Seeker: register, choose locality/language, enter skills/interests and optional investment budget, discover/filter listings, view business profile, apply/express interest, save listings, track status, report abuse.
- Owner: create business profile, request verification, publish opportunities, review/shortlist applicants, contact with consent, close or expire listings.
- Admin: review identity/business evidence and listings, handle reports, suspend fraudulent listings, track outcomes.
- Business profiles are the foundation: one business can offer jobs, working partnerships and franchises. Verification is evidence-based, not bought.
- Listings have clear terms, pay or investment range, work hours or partnership expectations as appropriate; expiry/status. Distinguish employment from investment opportunities. No fake jobs, candidate deposits, guaranteed returns, or public display of private contact/document data. Use consent, access control, reporting and audit history. Franchise/partnership deals are introductions only; professional legal review is required before production launch.

## Proposed engineering approach
React + TypeScript mobile-first progressive web app; Java/Spring Boot modular monolith; PostgreSQL (full-text search, PostGIS when needed); Spring Security; object storage for private verification records; OTP/notification provider interfaces; Docker and CI. Start with simplest working local development setup. Use provider stubs for local development and do not claim real OTP/payment/verification until integrated. Avoid microservices, Kafka, Kubernetes, native apps and Elasticsearch until evidence justifies them.

Core domains: users/roles, business profiles and ownership, verification, opportunities with shared fields and type-specific details, applications (unique per user/opportunity), saved opportunities, reports, notifications. Common opportunity fields: id, businessId, type, title, description, locality, status, createdAt, expiresAt. Job details: compensation, pay period, work hours, skills; partnership: role, capital expectations, proposed ownership/profit terms; franchise: investment range and authorization details. Suggested status flows: business pending/verified/rejected/suspended; opportunity draft/pending/published/closed/expired; application submitted/shortlisted/accepted/rejected/withdrawn. Enforce permissions and transitions server-side. Design detailed schema and API contracts before implementing.

## First Codex task
Read this brief. Inspect the selected folder/repository. If empty, propose a clean greenfield structure. Create a concise product requirements document, architecture/design notes, entity relationships, API contracts and phased implementation backlog with acceptance criteria. Mark proposals vs founder decisions and open questions. Recommend a first vertical slice (business profile -> verified job listing -> search -> application), and present the plan before writing production code. Keep the other MVP categories in the extensible design. When implementation is authorized, build iteratively with migrations, tests, sample data, local run instructions, secure defaults and no production secrets; verify build/tests at each step. Keep business validation separate from engineering assumptions. Do not deploy, buy services, send messages or collect real identity documents without explicit authorization.

## Open decisions
Brand availability, pilot geography, founder budget, customer validation, exact prices, detailed verification and privacy policies, legal structure/compliance, production hosting/providers, final stack versions, and UI branding are not finalized. Prior mockups and financial scenarios were illustrative, not actual market observations. This brief is a condensed handoff, not the full chat transcript.
