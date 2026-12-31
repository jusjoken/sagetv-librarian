# Next steps (resume January 2027)

## Phase 0 — environment
- [x] Create the test share; seed media (20 TV shows, movies, legacy sets)
- [x] `sagetv-test`, `sagetv-test-encoder`, `emby-test` (pinned), `plex-test` (claimed) up; mounts verified isolated
- [ ] In the UIs: SageTV → Schedules Direct account + lineup, assign lineup to Fake Tuner 1/2, create favorites (30 Rock, The Office…); Emby wizard + libraries + API key; Plex libraries + token
- [x] Guide data: Schedules Direct entered by the user in the test server UI (D12: seeded from the existing plugin-equipped server dir)

## Phase 1 — fake tuner
- [x] In `sagetv-test-encoder`: `--bind`, `--map`, multi-port tuners, `--fail-after/--fail-every`, TS output, Dockerfile, CI → `ghcr.io/jusjoken/sagetv-test-encoder:latest`, Unraid template (`unraid/sagetv-test-encoder.xml` in that repo)
- [x] Encoder container deployed (two ports 9000/9001, `--user 99:100`, recordings share at `/var/tv`)
- [x] Register two fake tuners in `sagetv-test` (by properties) — detected on start
- [ ] Confirm favorites record on the fake tuners and `RecordingCompleted` fires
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
