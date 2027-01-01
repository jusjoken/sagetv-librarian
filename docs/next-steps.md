# Next steps (resume January 2027)

## Phase 0 — environment
- [x] Create the test share; seed media (20 TV shows, movies, legacy sets)
- [x] `sagetv-test`, `sagetv-test-encoder`, `emby-test` (pinned), `plex-test` (claimed) up; mounts verified isolated
- [x] In the UIs: Schedules Direct + lineup on both fake tuners, favorites created; Emby wizard/libraries; Plex libraries (done by user 2026-12-31)
- [x] Guide data: Schedules Direct entered by the user in the test server UI (D12: seeded from the existing plugin-equipped server dir)

## Phase 1 — fake tuner
- [x] In `sagetv-test-encoder`: `--bind`, `--map`, multi-port tuners, `--fail-after/--fail-every`, TS output, Dockerfile, CI → `ghcr.io/jusjoken/sagetv-test-encoder:latest`, Unraid template (`unraid/sagetv-test-encoder.xml` in that repo)
- [x] Encoder container deployed (two ports 9000/9001, `--user 99:100`, recordings share at `/var/tv`)
- [x] Register two fake tuners in `sagetv-test` (by properties) — detected on start
- [x] Favorites record on the fake tuners: 30-min episode → 172 MB valid MPEG-TS (1800.6 s); STOP/START at the episode boundary works without `SWITCH`
- [x] `RecordingCompleted`/`RecordingStopped` both observed by the plugin listener
- [x] FAIL_AFTER → `SEEKER HAS DETECTED A HALT IN THE ENCODER` → new segment (4 segments in 12 min)
- [x] Files stay flat in `/var/tv` (`Title-Episode-<airingID>-0.ts`), not mounted in emby-test/plex-test

## Phase 2 — plugin v0.1
- [x] `plugin/`: Gradle project against `Sage.jar`; dev manifest + `deploy.sh` (installs via sagex API)
- [x] Event listener → rules → path builder → safe move → `videoDirectory` + `setFiles()` → notify (v0.1.0; first real relocation 2026-12-31: two episodes + Phoenix sidecar, DB relinked, sources removed by core)
- [x] Persisted job queue; config via plugin settings (toggles instead of a rules table for v0.1; path mappings, Emby key, Plex token)
- [x] Emby API key / Plex token set on the test server; `POST /emby/Library/Media/Updated` → 204 and `/library/sections/1/refresh?path=` → 200; both servers indexed S03E16 at the mapped paths with correct S/E (rows 1, 11 pass). Neither indexed the 69-second partial (S03E17) — re-verify with a longer partial.
- [x] Event path confirmed 2026-12-31 14:30: recording ended → queued → relocated in 4 s → Emby 204 / Plex 200 → both show S03E18. v0.1.1: complete recordings act on `RecordingCompleted` (posted after metadata embedding); `RecordingStopped` only for partials with a 60 s grace
- [x] Test matrix rows 1–11, 13, 14 run (see test-environment.md results log); open: 12

## Real content / soak
- [x] `sagetv-iptv-encoder` (separate repo) records Pluto TV CA with guide data into the test server
- [ ] Let favorites on IPTV channels record for a few days; review Librarian log, Emby/Plex matching, playback in SageTV/Emby/Plex
- [ ] IPTV encoder v0.2: discovery/`PROPERTIES`, `AUTOINFOSCAN` channel list, optional audio transcode test (SageTV clients with AAC), Windows run

## Phase 3
- [x] Multi-segment policy (`parts`/`skip`, D13)
- [x] Comskip ordering: Commercial Detector API wait + sidecar settle (0.1.6)
- [x] NFO writing option (0.1.7; Emby reads plot/genres from it)
- [x] Windows SageTV (VM) install test: 49 relocations via NTFS hard links
- [ ] Orphan sidecars for deleted segments (match by airing-id base, not per segment)
- [x] Pre-1900 air dates/years treated as unknown (0.1.9; XMLTV imports produced `0001-01-01` names)
- [x] Fixed `librarian.jar` package name; CI + tag-driven release workflow (zip, md5, `librarian.xml`)
- [ ] Guide drift: IPTV (Pluto) re-imports can change a recorded airing's episode after Librarian
      named the file (three cases seen). The IPTV tuner now drops past programmes from its guide;
      consider an optional "re-sync names when SageTV's metadata changes" pass later.
- [ ] "adopt existing" pass (row 12) — discussed; likely out of v1
- [ ] Windows path handling; docs for users; plugin repository submission (OpenSageTV plugin manifest)

## Open design questions to settle while implementing
- How to set `MediaFile.videoDirectory`: class placed in package `sage` vs reflection.
- Whether Plex notify uses the per-directory refresh only, or also a periodic full scan safety net.
- NFO content: title/plot/aired/season/episode only, or also actors/genres from SageTV.
