# Phase 11 demo architecture

## Profiles and storage

The regular application uses the default `local` profile and its existing `./data/taskmailassist` H2 database. The `demo` profile selects `./data/demo/taskmail-demo`, keeps generated files under `./data/demo/files`, disables the H2 console and scheduled Phase 7 rules, and blanks provider credentials. An environment post processor checks the effective datasource URL before datasource initialization and fails startup if it points elsewhere.

```mermaid
flowchart LR
  Browser --> DemoLogin[POST /demo/start]
  DemoLogin --> Guest[Unique DEMO user]
  Guest --> Workspace[Owned workspace and sample orders]
  Browser --> Auth[Session and CSRF]
  Auth --> Gate[Server session gate]
  Gate --> Workspace
  Workspace --> H2[Demo-only H2 file]
  Workspace --> MockMail[Local Outlook/Gmail draft simulation]
```

Each visit creates a random user ID, login ID, session ID and owned workspace. Existing owner checks apply to all workspace APIs. `DEMO` is excluded from profile and administrator routes. Logout and expiry mark the session ended before removing every owned workspace (foreign-key cascades remove workspace records, including tasks, templates, drafts, documents, attachments and integration records), then remove the demo user. A failed cleanup is retained for the 15-minute retry job. Manual reset deletes that guest's owned workspaces and clears that browser's per-user local store while preserving the session's original maximum lifetime.

## Session lifecycle

The server enforces configurable 60-minute inactivity and a fixed 180-minute maximum. The session status endpoint is polling-only and does not update activity. App requests carry `X-Demo-Interaction` only after a browser click, key, input or change event; the root page request also counts as activity. A user can continue an idle session using the explicit POST endpoint. The browser displays a bilingual warning five minutes before the earlier deadline; it cannot extend the three-hour limit.

```mermaid
stateDiagram-v2
  [*] --> Active: Try Demo
  Active --> Active: User interaction / idle clock reset
  Active --> Warning: 5 minutes remain
  Warning --> Active: Continue (idle only)
  Active --> Expired: 60 minutes idle or 180 minutes total
  Warning --> Expired: Deadline reached
  Expired --> Cleanup: Block access immediately
  Cleanup --> [*]: Delete workspace data and user
```

## Mail safety

The existing Outlook demo provider is reused. Gmail demo drafts return local mock IDs. Demo OAuth authorization and callback URLs are denied in the demo security rules; the scheduled Phase 7 mail automation is disabled. Successful simulated saves appear through the new workspace mailbox endpoint. No provider credentials are read by the demo workflow and no actual mailbox is contacted.

## Known boundaries

The application's pre-existing timer and automation features remain available as workspace UI features, but the Phase 7 scheduled runner is disabled. Generated documents are stored in the existing workspace-scoped H2 document tables; the demo file-root is reserved for any file-backed artifacts and is deleted per user on cleanup. Browser-pixel and real mobile-device checks require a browser/device environment and were not available during this run.
