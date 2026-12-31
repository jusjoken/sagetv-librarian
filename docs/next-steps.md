# Next steps (resume January 2027)

## Phase 0 — environment
- [ ] Create the test share; seed media (see test-environment.md, `local/` for real paths)
- [ ] `sagetv-test`, `emby-test` (pinned), `plex-test` containers up; isolation check passed
- [ ] Decide guide-data source for `sagetv-test` (fresh Schedules Direct vs restored live `Wiz.bin` with tuners stripped)

## Phase 1 — fake tuner
- [x] In `sagetv-test-encoder`: `--bind`, `--map`, multi-port tuners, `--fail-after/--fail-every`, TS output, Dockerfile, CI → `ghcr.io/jusjoken/sagetv-test-encoder:latest`, Unraid template (`unraid/sagetv-test-encoder.xml` in that repo)
- [ ] Deploy the encoder container on Unraid (two ports 9000/9001, `--user 99:100`, recordings share at `/var/tv`)
- [ ] Register two fake tuners in `sagetv-test`; confirm favorites record and `RecordingCompleted` fires
- [ ] Confirm files stay flat in `/var/tv` and are invisible to emby-test/plex-test

## Phase 2 — plugin v0.1
- [ ] `plugin/`: Gradle project against `Sage.jar`; manifest (`SageTVPluginsDev.xml`) with id `librarian`
- [ ] Event listener → rules → path builder → safe move → `videoDirectory` + `setFiles()` → notify
- [ ] Persisted job queue; config via plugin properties (rules table, path mappings, Emby API key, Plex token)
- [ ] Run test matrix rows 1–8, 10, 11, 13, 14

## Phase 3
- [ ] Multi-segment policy; sidecar/comskip ordering; "adopt existing" pass (row 12)
- [ ] Windows path handling; docs for users; plugin repository submission (OpenSageTV plugin manifest)

## Open design questions to settle while implementing
- How to set `MediaFile.videoDirectory`: class placed in package `sage` vs reflection.
- Whether Plex notify uses the per-directory refresh only, or also a periodic full scan safety net.
- NFO content: title/plot/aired/season/episode only, or also actors/genres from SageTV.
