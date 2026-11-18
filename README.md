# EB — Explore Business

**Foundation draft 0.1 · 18 November 2026 · Awaiting founder review**

EB is a hyperlocal marketplace for finding work, joining a business as a working partner and discovering franchises. A single verified business can publish several kinds of opportunity. The proposed pilot starts by proving that local introductions result in people starting work or entering a business arrangement.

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

**Recommended first demonstration.** A cafe owner creates a business, a reviewer verifies its evidence, and the owner submits a part-time job with hours and a pay period. After moderation, a seeker finds the job by locality, applies once and sees a receipt. Use a fictional business and synthetic evidence. Complete this loop before expanding the applicant desk or adding the other listing forms.

| Decision area | Current basis | Decision owner and point of review |
|---|---|---|
| Product and stack | Founder direction supports three MVP categories, a single business identity, free seeker discovery/applications and introductions only. The requested stack is React, TypeScript, Java, Spring Boot and PostgreSQL. | Retain these as the baseline across documents. |
| Architecture | The brief proposes a PWA and modular monolith. This draft proposes one API origin, cookie sessions, type-specific details and a PostgreSQL-backed discovery path. | Technical lead and founder at foundation review. Record exact supported runtime/library versions before the first implementation. |
| Participation and authority | Proposed baseline permits public browsing, one person's seeker and owner roles, owner-only business management, separate reviewer access and human review of verification and listings. | Founder and operations lead confirm who may represent a business and who may approve or suspend it before phase 1. |
| Trust and privacy | Draft proposes a separate, revocable per-application permission to reveal contact, private evidence and logged moderation. Detailed evidence types, access, review/appeal, retention and deletion periods remain open. | Founder, operations and privacy/legal advisers before processing real participant data. |
| Success | The brief names confirmed livelihood/business outcomes as the north star. This draft counts once per accepted application after independent seeker and business confirmation. | Founder validates follow-up burden, counting window and handling of disputes at foundation review. |
| Market and brand | One Hyderabad cluster, English/Telugu, interview targets, price points and budgets are proposed. The name and commercial model are unvalidated. | Founder selects the cluster, segments and research budget before fieldwork; confirms name availability and commercial terms before launch. |
| Operations and launch | Production hosting, providers, legal entity, operating policies, budget and targets for service and moderation remain open. | Founder and technical lead evaluate providers and costs. Obtain professional legal review of partnership/franchise introductions and employment terms before production launch. |

To review the foundation, start with the product requirements and the mobile journeys. Then follow the same job through architecture, schema and API. Record the decision, date, owner, rationale and affected documents here when resolving an open item. The roadmap defines what each implementation change must document.
