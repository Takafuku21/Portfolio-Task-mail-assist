# Phase 11 implementation report

Date: 2026-12-22 (Asia/Tokyo)

## A — demo environment

Added the `demo` Spring profile, isolated H2/file roots, pre-initialization datasource guard, unique guest account/workspace provisioning, role restrictions, server-side idle/max session checks, warning/continue endpoints, logout cleanup, 15-minute expired-session cleanup retry, and manual reset. Reset and logout target all workspaces owned by the current guest. Existing workspace authorization remains the data boundary.

## B — simulated email

Reused the existing Outlook `DEMO` provider. Added local Gmail mock draft IDs, an enabled Gmail demo control, a demo mailbox listing successful simulated saves and a demo-only deny rule for OAuth endpoints. No external mail sends were made. The scheduled Phase 7 runner remains disabled by default in the demo profile.

## C — business walkthrough

The guest gets a trade workspace with three fictional orders and normal UI features for import/export, templates, document generation, drafts and attachments. Added `samples/phase11-demo-orders.csv`, reset/session UI and responsive warning styling. Existing browser language selection supplies the bilingual login; the warning and reset controls are bilingual.

## D — verification

`mvnw.cmd clean package -q` completed successfully: 42 tests, 0 failures, 0 errors, 0 skipped; `target/taskmail-assist-0.0.1-SNAPSHOT.jar` was produced. Unit tests cover separate guest IDs/workspaces, idle expiry, max-duration expiry and the fail-closed datasource guard. Packaged-JAR HTTP smoke verified three sample orders, guest separation (cross-guest HTTP 403), OAuth blocking (HTTP 403), Outlook and Gmail simulated saves (HTTP 200), two mailbox drafts, manual reset, and duplicate concurrent Try Demo submissions producing one workspace. An override to `jdbc:h2:mem:regular` exited before datasource initialization. Visual browser workflows remain outstanding because no browser runner was available; no screenshot is claimed.

## Launch

```powershell
java -jar target\taskmail-assist-0.0.1-SNAPSHOT.jar --spring.profiles.active=demo
```

URL: `http://localhost:8080/login`. Data is isolated at `data/demo/taskmail-demo`; demo files are scoped under `data/demo/files`. Existing SAP sample workbooks are in the repository root; the new CSV is in `samples/phase11-demo-orders.csv`.

## Changed areas

- Profile, datasource guard, guest lifecycle, security, mailbox simulation and mapper/schema changes under `src/main/java` and `src/main/resources`.
- `samples/phase11-demo-orders.csv`.
- README and the Phase 11 guide, architecture, manual test, release checklist and this report.

## Outstanding

- Real browser verification of imports, generated document download/attachment, simulated save-to-mailbox flow and mobile behavior.
- Shortened-duration integration verification of both expiry paths and scheduled cleanup retry.
- Screenshots under `docs/screenshots/` after browser checks.
- Phase 12 can build on this disposable demo foundation by adding explicit persisted inbox message records and a browser-driven end-to-end suite.
