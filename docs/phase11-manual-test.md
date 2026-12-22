# Phase 11 manual test record

## Automated HTTP smoke checks

Executed against the packaged JAR using the demo profile on port 18081. The login page rendered Try Demo, a guest session started, the workspace returned three fictional orders, two visitors received distinct workspace IDs, and cross-visitor access returned HTTP 403. The demo OAuth authorization route returned HTTP 403. Outlook and Gmail simulated save endpoints both returned HTTP 200 and the mailbox returned both saved drafts. Manual reset returned HTTP 200 and left the visitor with no server workspace. A deliberately wrong demo datasource URL was rejected by the environment post processor before datasource initialization.

Two concurrent `POST /demo/start` requests carrying the same login-page session cookie created one active guest session and one owned workspace.

## Browser and device checks

No Chrome, Edge, Playwright or browser automation executable was available in the execution environment. No screenshot or visual mobile-device assertion is claimed. The responsive layout inherits the Phase 10 stylesheet and the new session banner has a narrow-screen stacked layout.

## Required scenarios to complete in a browser

- Confirm both languages on login, guest workspace, mail integration, reset and warning.
- Import the sample CSV and the existing XLSX, generate and download both document types, attach a generated file, save Outlook and Gmail simulated drafts and review the mailbox list.
- Leave a session idle for a shortened test duration and confirm server-side expiry; separately test the fixed maximum duration and the cleanup retry path.
- Repeat the primary workflow at 375/390/768/1024/1440px and confirm keyboard navigation and focus visibility.
- Confirm sign-out removes records and a new guest starts with a fresh workspace.
