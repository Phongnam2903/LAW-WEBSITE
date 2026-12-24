# Implementation Decisions

The requirements left the questions in [assumptions-open-questions.md](assumptions-open-questions.md) open.
The code needed an answer to build the features, so each row below records the default it uses.
**None of these has been approved by the firm yet.** Changing one later is a code or configuration change, not a redesign.

## Business rules

| Question | Default in the code |
|---|---|
| `OQ-03` Case lifecycle | `OPEN`, `IN_PROGRESS`, `ON_HOLD`, `CLOSED`. Only `SUPER_ADMIN` may reopen a closed case. |
| `OQ-04` Permissions | `SUPER_ADMIN`: everything. `LEGAL_ASSISTANT`: all leads, cases, appointments and documents. `LAWYER`: only leads assigned to them and cases they belong to; cannot assign work. `CONTENT_CREATOR`: website content only. The allowed roles of every endpoint are in [10-openapi.yaml](10-openapi.yaml). |
| `OQ-05` Lead to case | Only a `QUALIFIED` lead, once. The lead becomes `CONVERTED`; its documents stay reachable from the case. |
| `OQ-06` Duplicate leads | Nothing is merged or rejected. The lead page lists earlier leads that look like the same person. |
| `OQ-07`, `OQ-08` Retention and deletion | Deleting a document hides it; the stored file is kept. Nothing is purged automatically. |
| `OQ-09` Notifications | In the app only, live over WebSocket: a new lead, an assigned lead or case, and appointment changes. Email is used only for password-reset codes. |
| `OQ-12`, `OQ-20` Consent | The public form requires consent and stores when it was given. The privacy page is a draft that **needs the firm's legal review**. |
| `OQ-13` Channels | Zalo and Messenger are links. Leads from other channels are typed in by staff with their source. |
| `OQ-14`, `OQ-21` Publishing | Services, articles and lawyer profiles are published by content staff. Only `SUPER_ADMIN` publishes a case study, after confirming that it is anonymized; every later edit withdraws it for a new review. |
| `OQ-15` Lost leads | A reason is required. |
| `OQ-16`, `OQ-24` Appointments | A guest states a preferred time and form; staff create the appointment. There are no automatic reminders and no clash detection. |
| `OQ-17` Audit log | Create, update, delete, publish, sign-in and download are recorded, with changed values where they matter. Kept indefinitely. |
| `OQ-18`, `OQ-25` Language | Vietnamese only. |
| `OQ-22` Dashboard | Leads by status, source and day, cases and appointments by status, and upcoming appointments, limited to what the reader may see. |

## Technical rules

| Question | Default in the code |
|---|---|
| `OQ-23` Sessions | 15-minute access token kept in memory; 7-day refresh token in an HttpOnly cookie, replaced on every use. Locking an account takes effect at once. |
| `OQ-23` Passwords | 10 to 72 characters with a letter and a digit. Five failed sign-ins in 15 minutes block that address and account. Reset codes last 10 minutes and allow five guesses. |
| `OQ-29` Files | PDF, Word and images up to 25 MB, checked by content. Download links last 5 minutes. **Files are not scanned for viruses.** |
| `OQ-32` Lists | 20 items a page, 100 at most. |

## Consequences to know before going live

- The website and the API must share a site (for example `www.firm.vn` and `api.firm.vn`), or the browser will not send the refresh cookie.
- Rate limits are counted in the memory of one backend instance. `/api/agent/chat` has no limit of its own: add one at the reverse proxy, because each question costs a model call.
- The proxy must set, not append, the `X-Forwarded-*` headers; the limits rely on the client address.
- Contact details come from `NEXT_PUBLIC_CONTACT_*`. Any left empty show placeholder values.

## Not decided by the code

`OQ-01`, `OQ-02`, `OQ-10`, `OQ-11`, `OQ-19`, `OQ-26`, `OQ-27`, `OQ-28`, `OQ-30`, `OQ-31`, `OQ-33`, `OQ-34` and `OQ-35` need an
answer from the firm: service levels, backups, data migration, hosting, monitoring and measurable targets.
