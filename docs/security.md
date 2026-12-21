# Security

What the system protects, which decisions were made and what remains. The pieces
live in `com.saludxpert.seguridad` and the use cases in `com.saludxpert.servicios`.

Convention: anything that does not remove functionality and can wait until the
software works is noted in the **Backlog** section of this file instead of being
dropped. Non-security items go to `docs/backlog.md`.

## What changed from v1

| v1 problem | v2 state | Finding |
|---|---|---|
| You could register and then not log in (different tables) | Account and profile are created together in one transaction; login reads the same table | H-01 |
| Doctors, receptionists and administrators had no way in | A single login for everyone; the administrator is created on first run | H-02 |
| The role depended on the email suffix | The role lives in the database and is set by the system | H-03 |
| Minimum password: "not empty" | Password policy and Argon2id | H-07 |
| Receptionist's initial password = her phone number | Random temporary password; change is enforced server-side | H-07 |
| Different messages for unknown email and wrong password | Always the same message and the same response time | H-07 |
| No attempt limit | 15-minute lock after 5 failures | H-07 |
| Anyone could see health data and all appointments | Role-based access, doctor-patient relationship and auditing; each patient sees only their own appointments | H-04, H-11 |
| Database errors hidden | They propagate; if a clinical access cannot be audited, the data is not delivered | H-06 |
| Duplicate bookings, no schedule rules | The database prevents double booking; schedule rules are validated server-side | H-05 |

## Passwords

**Algorithm: Argon2id** (Bouncy Castle), with 64 MiB of memory, 3 passes and 1 thread
(about 200 ms per verification). It is OWASP's first choice and exceeds their
minimum (19 MiB, 2 passes, 1 thread). We moved from BCrypt, which v1 used, because
there was no data to migrate:

- Argon2id needs a lot of memory, which makes GPU attacks expensive; BCrypt does not.
- It does not silently truncate the password at 72 bytes (BCrypt does).
- The parameters travel inside the hash (standard PHC format), so they can be raised
  in the future and old hashes are updated on the next login (`necesitaRehash`).

Guarantees verified by tests: it matches the official Argon2id reference vector; a
hash with out-of-range parameters (for example 9 GB of memory) does not verify and
does not allocate the memory (without that cap the test ends in `OutOfMemoryError`);
the comparison is constant-time.

Rules for a new password (`PoliticaPassword`): 10 to 128 characters, with letters and
digits, not in a short list of common passwords, and not containing the email's user
name. Temporary passwords (12 random characters, no easily confused ones) are shown
once to the administrator and never stored.

## Login and lockout

- **Emails that exist are not revealed.** Unknown, malformed, deactivated account and
  wrong password all produce the same message. If the email does not exist, a fake
  verification still runs; measured with BCrypt the timing difference was 282 ms vs
  277 ms, and the mechanism is the same with Argon2id.
- **Lockout:** 5 failed attempts lock the account for 15 minutes. While locked no
  further attempts accumulate, and only someone typing the correct password gets a
  notice. After it expires, the counter starts from zero.
- Changing the password with a wrong "current" password also counts as a failed attempt.
- **Temporary password = limited access, enforced server-side.** While the session has
  a pending change, the only thing any service allows is changing the password. It
  does not depend on the screen enforcing it.

## Who can do what

A single table, in `Autorizacion.java`. Least privilege applies:

| | Patient | Doctor | Reception | Administrator |
|---|---|---|---|---|
| Book, reschedule and cancel own appointments | yes | | | |
| See own agenda, attend appointments (start and finish) and cancel own ones with a reason | | yes | | |
| See all appointments; book, reschedule and cancel others' | | | yes | |
| Search patients and see their basic data | | | yes | no |
| See the clinical record | own only | only patients with a non-cancelled appointment | no | no |
| Record consultation notes while attending; read own notes | reads own | writes and reads own | no | no |
| Manage the waiting list (add and remove) | | | yes | |
| View appointment reports (counts only, no patient data) | | | | yes |
| Configure the center, schedule, closed days and each doctor's schedule | | | | yes |
| Manage doctors, receptionists, specialties and accounts | | | | yes |
| View the audit trail | | | | yes |
| View the specialty/doctor directory (name and specialty only) | yes | yes | yes | yes |
| Edit own profile | contact and health | phone | phone | no profile |
| Change own password | yes | yes | yes | yes |

**Minimal data exposure.** The directory everyone sees only carries name and specialty
(`DoctorPublico`), never cedula, phone, age or email; only the administrator sees full
staff data. Patient search requires at least 2 characters, returns at most 50 results
and only basic data. A deactivated doctor is neither listed nor bookable.

Screens do not decide permissions: each service receives the `Sesion` and checks with
`sesion.exigir(permiso)`. A patient asking for someone else's or a nonexistent
appointment gets the same error; so does a doctor with no appointment with the patient.

## Auditing

Recorded: logins (successful and failed), password changes, account creation and
deactivation, creation of the first administrator, **every clinical record read by a
doctor**, every appointment booked, cancelled or rescheduled, every consultation note
written, waiting-list additions and removals, changes to center configuration,
schedule, closed days, specialties and staff data, and profile edits (the fact of a
change is recorded, never the values). It is an append-only log. Details never include
passwords or health data. Clinical reads are audited in mandatory mode: if the audit
write fails, the data is not delivered.

## First administrator

The schema ships with no account or known password. On first run,
`PrimerArranqueServicio` reports whether the first administrator must be created and
only works while none exists; the first-run wizard creates it.

## Security backlog

Ordered from most to least important. None removes functionality; they are handled once
the software works.

**Before using real patient data**
- **Encrypted database connection** (`sslMode=REQUIRED`; an example is already in
  `config/application.example.properties`) and a **least-privilege database user** in
  production (today the development user can do everything because migrations create
  tables). Stage 8.
- **Disk encryption** for the database server and backups. Deployment, not code.
- **Clinical data is not field-encrypted** (H-11, partial). Access control, the
  doctor-patient relationship and auditing exist. Field encryption requires key
  management and is deliberately deferred until that is decided.
- **Self-service password recovery.** Today only the administrator can reset it. An
  email-based "forgot my password" needs a mail service.
- **The audit trail can be altered by anyone with database access.** A tamper-proof log
  would require hash chaining or shipping entries elsewhere. Retention and rotation are
  also undefined.
- **Exported PDF agendas contain patient names.** The doctor and reception can export
  them and the file goes wherever the user chooses; there is no protection or automatic
  deletion. Decide a policy before real data is used.

**Hardening improvements**
- **Audit patient searches.** They are not recorded today (only basic data, minimum text
  and a 50-result cap). If you want to know who looked up whom, it is one more line in
  `PacienteServicio.buscar`.
- **Deactivated patient accounts:** reception can still book appointments for them.
  It does not matter today (patients cannot be deactivated from the UI), but it must be
  decided if that is added.
- **Two-factor authentication (TOTP)** for administrators and doctors.
- ~~**Session timeout on inactivity.**~~ Done: the main panel logs out after inactivity.
- **Database secret in a user text file.** It can move to a system store (Windows
  Credential Manager, Keychain) during packaging.
- **Pepper** (an application-side secret mixed into the password before Argon2id):
  deferred for now because it complicates rotation; revisit if field encryption is
  adopted and key management exists.
- **Review Argon2id parameters** every two years or when the target hardware changes.
  Raising them only means changing `ParametrosArgon2.PRODUCCION`: hashes are updated on
  login.
- **Rate limiting on booking and cancelling** (today only a per-patient pending cap
  exists, which prevents hoarding slots but does not stop someone booking and
  cancelling in a loop).
- **Dependency vulnerability scanning** (OWASP Dependency-Check): runs in CI weekly
  or on demand (`mvn dependency-check:check` locally); add the `NVD_API_KEY` repository
  secret to speed the NVD sync up.
- **Installer signing** and integrity checks. Bouncy Castle is a signed JAR: packaging
  must avoid shading it into one JAR (that breaks the signature). The app image keeps
  the dependencies as separate JARs.
- **Review the logs when building the UI:** no level (not even DEBUG) may write
  personal or health data.

**Accepted limitations (decisions made)**
- **Lockout is per account**, so anyone knowing an email can lock that account for 15
  minutes. The administrator can reactivate it and the lock expires by itself.
- **Passwords travel as `String`**: JavaFX hands the password field over as text and
  it cannot be reliably erased from memory.
- **First run with two instances at once:** two administrators could be created.
  Unlikely and without real risk.
- **Role-like emails:** a patient can register as `something@doctor.saludxpert.com`.
  It grants no privilege; those domains could be blocked to avoid confusion.
- **A doctor cancels only own appointments** and must give a reason; he does not have
  the time limit a patient has.
- **Cedula required for patients** (see `docs/database-schema.md`).
