# Phase 11 release checklist

- [x] Keep demo H2 path separate and fail closed when the effective demo datasource URL differs.
- [x] Add profile-only guest start and a unique least-privilege `DEMO` identity.
- [x] Use the existing workspace owner checks for guest data separation.
- [x] Enforce idle and maximum limits on the server, expose warning state and provide explicit continue.
- [x] Add logout cleanup, cleanup retry scheduling and manual reset.
- [x] Block demo OAuth entry points and keep scheduled automation disabled.
- [x] Reuse Outlook demo account and add a Gmail mock; expose saved drafts through a mailbox endpoint.
- [x] Add bilingual Try Demo and a responsive warning/reset UI.
- [x] Add fictional order CSV and setup/architecture/manual-test documentation.
- [x] Full JUnit suite and Maven packaging: 42 tests, 0 failures, 0 errors; JAR produced.
- [x] Packaged-JAR HTTP smoke: guest, sample orders, separation, OAuth block, simulated Outlook/Gmail save, mailbox listing and reset.
- [x] Confirm a demo datasource override is rejected before application initialization.
- [ ] Full browser workflow, visual and device test; execution environment has no browser runner.
- [ ] Verify 60-minute expiry, three-hour hard cap and 15-minute cleanup with shortened production-profile timings in a browser run.
- [ ] Capture portfolio screenshots after the manual browser checks.
