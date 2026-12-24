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
| `OQ-07`, `OQ-08` Retention and deletion | Deleting a document hides it; the stored file is kept. Nothing is purged automatically. At a person's request, `SUPER_ADMIN` erases their personal data from the lead page; a lead that became a case is kept as part of the case file. |
| `OQ-09` Notifications | In the app, live over WebSocket, and by email. Staff: a new lead, assigned work, a client's message, due tasks. Clients: receipt of their request, appointments (with a calendar file), invoices, and that a message is waiting. Emails never contain the text of a message or document. |
| `OQ-12`, `OQ-20` Consent | The public form requires consent and stores when it was given. The privacy page is a draft that **needs the firm's legal review**. |
| `OQ-13` Channels | Zalo and Messenger are links. Leads from other channels are typed in by staff with their source. |
| `OQ-14`, `OQ-21` Publishing | Services, articles and lawyer profiles are published by content staff. Only `SUPER_ADMIN` publishes a case study, after confirming that it is anonymized; every later edit withdraws it for a new review. |
| `OQ-15` Lost leads | A reason is required. |
| `OQ-16`, `OQ-24` Appointments | A guest states a preferred time and form; staff create the appointment. Everyone involved is reminded by email 24 hours before. When a lawyer is already busy at that time, the booking is refused unless staff confirm the overlap. |
| Tasks and deadlines | The person in charge is reminded three days before, one day before, and once overdue. The client sees a deadline only when staff mark it as shared. |
| Client portal (`LI-02`) | Clients sign in with a code sent to the email of their request; there is no password. A case appears only after staff open it to the client. They see its status, appointments, invoices, messages, and the documents and deadlines marked as shared. Internal notes and activities are never shown. |
| Fees | Staff draft an invoice, send it, and mark it paid after checking the bank statement. It shows the firm's account with a VietQR code. It is a request for payment, **not a tax invoice**. |
| `OQ-17` Audit log | Create, update, delete, publish, sign-in and download are recorded, with changed values where they matter. Kept indefinitely. |
| `OQ-18`, `OQ-25` Language | Vietnamese only. |
| `OQ-22` Dashboard | Leads by status, source and day, cases and appointments by status, and upcoming appointments, limited to what the reader may see. `SUPER_ADMIN` and `LEGAL_ASSISTANT` also get reports for any period and an export of leads for Excel. |
| AI feedback | Visitors rate an answer. The question and answer are stored only then, and staff review the bad ones. |

## Technical rules

| Question | Default in the code |
|---|---|
| `OQ-23` Sessions | 15-minute access token kept in memory; 7-day refresh token in an HttpOnly cookie, replaced on every use. Locking an account takes effect at once. |
| `OQ-23` Passwords | 10 to 72 characters with a letter and a digit. Five failed sign-ins in 15 minutes block that address and account. Reset codes last 10 minutes and allow five guesses. |
| Two-step sign-in | Optional for each account, with an authenticator app and ten one-time recovery codes. An administrator can turn it off for someone who lost both. |
| Client portal session | Sign-in codes last 10 minutes and allow five guesses. The session is an HttpOnly cookie. |
| `OQ-29` Files | PDF, Word and images up to 25 MB, checked by content. Download links last 5 minutes. ClamAV scans every upload when `CLAMAV_HOST` is set, as in `docker-compose.prod.yml`; while the scanner is away, uploads are refused. |
| `OQ-32` Lists | 20 items a page, 100 at most. |

## Consequences to know before going live

- The website and the API must share a site (for example `www.firm.vn` and `api.firm.vn`), or the browser will not send the refresh cookie.
- Rate limits are counted in the memory of one instance of each service. The AI assistant answers 10 questions a minute and 200 a day for each address.
- The proxy must set, not append, the `X-Forwarded-*` headers; the limits rely on the client address.
- Contact details come from `NEXT_PUBLIC_CONTACT_*`. Any left empty show placeholder values.

## Left out on purpose

- Online payment (`LI-03`) needs a merchant contract with a payment provider. Bank transfer with a QR code replaces it.
- Full CRM, contract lifecycle, workflow engine and B2B management (`LI-01`, `LI-04` to `LI-06`) stay out of scope, as in the BRD.

## Not decided by the code

`OQ-01`, `OQ-02`, `OQ-10`, `OQ-11`, `OQ-19`, `OQ-26`, `OQ-27`, `OQ-28`, `OQ-30`, `OQ-31`, `OQ-33`, `OQ-34` and `OQ-35` need an
answer from the firm: service levels, how long backups are kept, data migration, hosting, monitoring and measurable targets.
