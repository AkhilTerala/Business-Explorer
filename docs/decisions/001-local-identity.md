# 001 · Local sign-in and private profiles

**18 December 2026 · Engineering decision for Session 2**

The founder requested account access before business onboarding. The original contact and evidence policies remain under review. No real delivery provider has been approved.

Use a short-lived code with the same request and verification contract for first registration and repeat login. Every new account receives only the seeker role. A business membership must later authorize owner commands independently of the account role. Only an audited privileged workflow may grant administrative access.

Use PostgreSQL for server-managed sessions and challenge state. This costs a database read per session-bearing request and allows immediate revocation and role checks. A separate environment key supplies domain-separated HMAC keys for phone lookup and challenge verification, and an AES-GCM key for contact encryption. Store the key version with the contact. Preserve this key across restarts and restores. Changing it requires a planned data migration.

The isolated local profile has a synthetic delivery adapter with a single-read in-memory inbox. Only the guest session that requested a fictional number can read its challenge. The inbox clears on restart. Anyone with demo access can request another challenge for the same fictional account. Use a separate disposable database and synthetic content. Outside local mode the test inbox is denied and delivery fails closed.

Before a real pilot, select and verify an SMS provider, design reliable delivery and outage recovery, review abuse controls and key rotation, and approve contact notices and retention. Test delivery independently before enabling real numbers. The demo does not verify possession of a phone.

## 19 December 2026 · Session 6.3 access changes

An independent administrative session can change access for a non-staff account with an explicit reason. The server revokes all current sessions on suspension. A new challenge must be issued after restoration. Successful code verification holds a shared account lock until the session is created. A concurrent suspension either blocks issuance or revokes the newly created session. A blocked verification consumes the challenge and returns the same failure as an invalid code.

This keeps membership, businesses, listings and submitted applications intact. An operator must independently review any business or listing that needs enforcement. The demo does not delegate staff privileges or establish production redress policy.
