# Test environment (Unraid docker)

Generic version. Concrete IPs/ports/pools for the author's box are in git-ignored `local/`.

## Principles
- Live SageTV, Emby and Plex (host networking) are never touched.
- Test containers: **bridge** networking, remapped host ports, own appdata, own share.
  They never mount the live media or live SageTV appdata paths.
- Different in-container paths per container on purpose — they exercise the path-mapping table.

## Containers
| Container | Image | Host ports | Mounts |
|---|---|---|---|
| `sagetv-test` | `sagetvopen/sagetv-server-java11` | web 8180→8080, server 42124→42024, 7918→7818 | `<share>/appdata/sagetv-test`→`/opt/sagetv`; `<share>/recordings`→`/var/tv`; `<share>/media`→`/var/media` |
| `sagetv-iptv-encoder` | `ghcr.io/jusjoken/sagetv-iptv-encoder:latest` (Pluto TV CA via `i.mjh.nz` guide + `jmp2.uk` URL template) | 9010, 9011, web 9090→9080 | `<share>/recordings`→`/sagetest/recordings`; state in `<share>/appdata/iptv-encoder` |
| `emby-test` | `linuxserver/emby:<same tag as live>` | 8196→8096 | `<share>/appdata/emby-test`→`/config`; `<share>/media/TV`→`/data/tvshows`; `<share>/media/Movies`→`/data/movies` |
| `plex-test` | `linuxserver/plex` | 33400→32400 (avoid 32401: live Plex binds it on localhost; don't map 1900/32410-14/32469) | `<share>/appdata/plex-test`→`/config`; `<share>/media/TV`→`/tv`; `<share>/media/Movies`→`/movies`; `VERSION=docker`, `PLEX_CLAIM` |
| `sagetv-test-encoder` | `ghcr.io/jusjoken/sagetv-test-encoder:latest` (`PORTS=9000,9001`, one process, two tuners) | 9000, 9001 | `<share>/recordings`→`/var/tv` (same path as sagetv-test) |

## Share layout
```
<share>/                      new share, pool-only, excluded from backups/mover
  appdata/{sagetv-test,emby-test,plex-test,tuner}
  recordings/                 SageTV test recording dir            (/var/tv)
  media/TV/                   destination + Emby/Plex library + SageTV import dir
  media/Movies/
  legacy/                     SageTV-style flat/.properties media for "adopt existing" tests
  tuner/clips/                optional canned TS clips
```
Phase B: point `/var/tv` (both sagetv-test and the tuner) at a path on a **different** pool/disk
to exercise the cross-filesystem copy path instead of hard links. Verify hard-link support once
with `ln` inside the share.

## Seeding test media
Source: the author's `TestMedia` backup (5-second fake `.m4v` files with `.properties`, `.nfo`, art;
heavily duplicated across subfolders). Choose, don't hash-dedupe:

| Source subfolder | Use | Destination |
|---|---|---|
| `KodiReady/TV/aTV`, `KodiReady/TV/bTV`, `KodiReady/bTV/The Office (US) (2005)` | baseline TV library (Emby/Plex layout + nfo) | `media/TV/` |
| `KodiReady/Movies/aMovies` (+ `aKids`, `Christmas`) | baseline movie library | `media/Movies/` |
| `TV/`, `Movies/` (SageTV `.properties`, non-standard names) | legacy adoption tests | `legacy/` |
| `MediaTest1/2/3`, `MediaTestTVsomeWatched`, `Originals`, `Temp`, `KodiReady/Music` | duplicates / out of scope | skip |

Exclude `*.playon` and `.deletedByTMM/`. Baseline shows overlap with likely favorites so new
recordings land in **existing** show folders.

```bash
S=<TestMedia path>; D=/mnt/user/<share>
mkdir -p $D/{appdata/{sagetv-test,emby-test,plex-test,tuner},recordings,media/TV,media/Movies,legacy,tuner/clips}
EX='--exclude=*.playon --exclude=.deletedByTMM/'
rsync -a $EX "$S/KodiReady/TV/aTV/" "$S/KodiReady/TV/bTV/" "$D/media/TV/"
rsync -a $EX "$S/KodiReady/bTV/The Office (US) (2005)" "$D/media/TV/"
rsync -a $EX "$S/KodiReady/Movies/aMovies/" "$D/media/Movies/"
rsync -a $EX "$S/TV/" "$D/legacy/TV/" ; rsync -a $EX "$S/Movies/" "$D/legacy/Movies/"
chown -R nobody:users $D && chmod -R u+rwX,g+rwX $D
```

## Bring-up
Done 2026-12-31 (templates in `unraid/`). Findings while doing it:
- A fresh `sagetvopen` install has **no web UI**; the test server was seeded by copying an
  existing server dir (Jetty, Vibe web client, Phoenix, BMT, sagex) minus caches
  (`userdata/Phoenix`, `fontcache`, logs, thumbnails, `SageTVPluginsDev.d/packages-build*`).
- Import directories live in `seeker/archive_directory=<path>,<mask>;…` (mask 1 = video);
  recording dirs in `seeker/video_storage=<path>,<bytes>,<rule>;`.
- Network encoders can be registered by properties alone (`NetworkEncoderManager` reads
  `mmc/encoders/<id>/encoding_host`); block used:

```
mmc/encoders/<id>/100/0/brightness=-1
mmc/encoders/<id>/100/0/broadcast_standard=
mmc/encoders/<id>/100/0/contrast=-1
mmc/encoders/<id>/100/0/device_name=
mmc/encoders/<id>/100/0/encode_digital_tv_as_program_stream=false
mmc/encoders/<id>/100/0/hue=-1
mmc/encoders/<id>/100/0/last_channel=
mmc/encoders/<id>/100/0/provider_id=0
mmc/encoders/<id>/100/0/saturation=-1
mmc/encoders/<id>/100/0/sharpness=-1
mmc/encoders/<id>/100/0/tuning_mode=Cable
mmc/encoders/<id>/100/0/tuning_plugin=
mmc/encoders/<id>/100/0/tuning_plugin_port=0
mmc/encoders/<id>/100/0/video_crossbar_index=0
mmc/encoders/<id>/100/0/video_crossbar_type=100
mmc/encoders/<id>/audio_capture_device_name=
mmc/encoders/<id>/broadcast_standard=
mmc/encoders/<id>/capture_config=8192
mmc/encoders/<id>/default_device_quality=
mmc/encoders/<id>/delay_to_wait_after_tuning=0
mmc/encoders/<id>/device_class=NetworkEncoder
mmc/encoders/<id>/encoder_merit=0
mmc/encoders/<id>/encoding_host=<ip>\:<port>
mmc/encoders/<id>/fast_network_encoder_switch=false
mmc/encoders/<id>/forced_video_storage_path_prefix=
mmc/encoders/<id>/last_cross_index=0
mmc/encoders/<id>/last_cross_type=100
mmc/encoders/<id>/live_audio_input=
mmc/encoders/<id>/multicast_host=
mmc/encoders/<id>/never_stop_encoding=false
mmc/encoders/<id>/video_capture_device_name=Fake Tuner 1
mmc/encoders/<id>/video_capture_device_num=0
mmc/encoders/<id>/video_encoding_params=Great
```
  SageTV logged `devices detected=[Fake Tuner 2 on …:9001, Fake Tuner 1 on …:9000]` on start.
- Hard links work across the share via `/mnt/user` (FUSE) when source and target are on the same pool.
- `time_zone=<IANA zone>` in `Sage.properties` overrides the JVM/container zone; a cloned config
  carries the source server's zone — fix it or log times and the guide display are shifted.
- Phoenix/BMT (present in the cloned config) writes a `<recording>.properties` sidecar for each
  completed recording (`ScrapedBy=Phoenix`, tvdb ids, OriginalAirDate) — exactly the kind of
  sidecar Librarian has to carry along, and a useful metadata source.
- Live TV from the web client sends `BUFFER` to the encoder; the test encoder rejects it, leaving
  empty `<tuner>-0.mpgbuf` files. Harmless; encoder `BUFFER` support is a possible enhancement.
- Neither Emby nor Plex noticed files appearing on the share by themselves (no inotify through
  the FUSE/bind mount); the explicit notifications are required.
- Hard links fail with EXDEV between two bind mounts of the same share (`/var/tv` and `/var/media`
  mounted separately), so the plugin falls back to copy. Mount one parent and point SageTV at
  subfolders if hard links are wanted.
- A recording interrupted by a server restart is kept as a partial recording (format re-parsed by
  `Ministry` at startup); whether the airing is resumed depends on the favorite's settings.

1. Create the share (pool-only). Seed media.
2. `sagetv-test` from an existing SageTV docker template: rename, Bridge, ports, mounts, same
   PUID/PGID as live. Start once, **stop the container**, then edit
   `appdata/sagetv-test/server/Sage.properties` (SageTV rewrites the file on exit, so edits made
   while it is running are lost — manual App. A):
   - `network_encoder_discovery=false`  ← prevents discovering live OpenDCT/network tuners
   - remove every `mmc/encoders/...` line (relevant if a live config was cloned)
   (Do **not** set `extended_filenames` / `use_season_episode_nums_in_filenames`; the plugin does
   not depend on SageTV's flat filenames — see decisions.md D10.)
   Start. Guide data: Schedules Direct plugin with the existing account (multiple servers are
   allowed) **or** restore a live `Wiz.bin` + `Sage.properties` backup, then apply the edits above.
   Recording dir `/var/tv`; import dirs `/var/media/TV`, `/var/media/Movies`.
3. `emby-test`: pinned tag; libraries TV→`/data/tvshows`, Movies→`/data/movies`; NFO reader on;
   real-time monitoring on; API key for the plugin; deletion enabled for a test user.
4. `plex-test`: claim token (expires in 4 min); libraries `/tv`, `/movies`; "Plex NFO" agents or
   defaults per test case; capture `X-Plex-Token`.
5. Isolation check: nothing live sees the test share; test Emby/Plex show the seeded libraries;
   a file dropped into `recordings/` is invisible to them.
6. Fake tuner: [sagetv-test-encoder](https://github.com/jusjoken/sagetv-test-encoder) (D11).
   On `START` it runs ffmpeg `testsrc2` + silence → MPEG-2/MP2 TS until `STOP`, so the file grows
   (SageTV polls `GET_FILE_SIZE`) and is valid MPEG-PS/TS. One container, `PORTS=9000,9001` (two
   tuners), `--user <PUID>:<PGID>` of sagetv-test, `<share>/recordings` mounted at `/var/tv`;
   `FAIL_AFTER=N` to force a mid-recording stop (multi-segment). Unraid template:
   `unraid/sagetv-test-encoder.xml` in the encoder repo. Register in SageTV setup as network encoders at
   `<host-ip>:9000` and `<host-ip>:9001`, assign the guide lineup; any channel tunes OK.
7. Plugin deploy loop: build against `appdata/sagetv-test/server/Sage.jar`; copy the JAR to
   `server/JARs/` and a `SageTVPluginsDev.xml` manifest to `server/`; `docker restart sagetv-test`;
   tail `server/sagetv_0.txt`.

## Test matrix
| # | Scenario | Expect |
|---|---|---|
| 1 ✅ | Favorite episode with S/E | in `media/TV/Show/Season NN/`; still a SageTV recording; visible in Emby+Plex after notify |
| 2 ✅ | Episode without S/E | date-based name; matched or shown via NFO |
| 3 ✅ | Movie | `media/Movies/Title (Year)/` |
| 4 ✅ | Favorite keep-at-most | oldest relocated file deleted by SageTV; Emby/Plex drop it after notify |
| 5 ✅ | Watched in SageTV before/after move | state intact after move |
| 6 ✅ (Emby) | Delete from Emby / from Plex | SageTV removes DB entry at next scan; no orphan |
| 7 ✅ | Same-FS vs cross-FS | hard link vs copy; no partial files visible to Emby/Plex |
| 8 ✅ | Restart mid-move / destination unwritable | queue resumes; source never deleted before DB update |
| 9 ✅ | Multi-segment recording | chosen policy applied |
| 10 ✅ | Rule with archive on | `IsLibraryFile` true; keep-at-most no longer applies |
| 11 ✅ | Path mapping | notifications use Emby-side and Plex-side paths |
| 12 | Legacy adoption (phase 3) | `legacy/` files relocated without losing metadata |
| 13 ✅ | Library rescan after relocation, with the Video Browser option "recorded files in import dirs = recordings" set each way | no duplicate imported-video entry; the file stays owned by the relocated MediaFile |
| 14 ⚠ | Rule archive on → off | already-archived files stay archived; un-archive via API does **not** make a Manual Recording (only the STV UI does) |

## Results log (2026-12-31, plugin 0.1.0–0.1.3 on the test stack)
- Rows 1, 2, 3, 11: favorites, a date-named episode and a movie relocated automatically on
  `RecordingCompleted`; Emby (`204`) and Plex (`200`) indexed them at the mapped paths, with
  correct S/E, premiere date (Season 2026) and movie match (2008).
- Row 4: keep-at-most 1 on a favorite deleted the older *relocated* 4-part recording; the plugin's
  `MediaFileRemoved` handler removed the orphan sidecar and sent Emby `Deleted` / Plex refresh.
  Note: manual (timed) recordings are exempt from keep-at-most while their `ManualRecord` exists.
- Row 5: `SetWatched` on a relocated file works (same Airing, favorite link intact).
- Row 6: deleting via Emby's API removed the file; SageTV's next verification pass
  ("Removing MediaFile because it failed verification") dropped the DB entry and the plugin
  notified both servers. Plex-side delete not yet exercised (same mechanism).
- Row 9: `FAIL_AFTER=150` → `SEEKER HAS DETECTED A HALT IN THE ENCODER` after ~60 s of no growth →
  new segment; a 12-minute recording produced 4 segments. Policy `parts` relinked them as
  `… - pt1.ts`…`pt4.ts` (4 segments in Wiz.bin); Plex stacked them into one episode with 4 parts;
  Emby showed one episode with a single source.
- Row 10: `MoveFileToLibrary` on a relocated file sets `IsLibraryFile` without moving it.
- Row 13: `RunLibraryImportScan` with `enable_converting_imported_videos_to_tv_recordings` true and
  false: "Attempted to add already existing file path to database", no duplicates.
- Row 14: un-archiving through the API (`MoveTVFileOutOfLibrary`) did **not** create a manual
  recording; that behaviour belongs to the default STV UI, not the core. Keep-at-most therefore
  resumes after an API un-archive.
- Very short partial (69 s) was not indexed by Emby or Plex; a 5-minute recording was.
- Not yet: row 7 hard-link path on a real server (copy path proven; link path unit-tested),
  row 8 (restart mid-move / disk full), row 12 (legacy adoption).

### Results log, continued (2026-12-31 evening, plugin 0.1.5–0.1.6)
- Row 7: with `sagetv-test` and the encoder mounting **one** parent (`/mnt/user/sagetest → /sagetest`)
  and SageTV's recording dir + Librarian's library folders under it, relocation logs
  `relocated via [HARDLINK]` and is instant. With two bind mounts of the same share it was always
  `[COPY]` (EXDEV). Changing the recording directory while a recording is in progress leaves that
  recording's `videoDirectory` on the old path (SageTV then asks the encoder for `/old/…-1.ts`) —
  stop recordings before re-pointing directories.
- The three recordings previously relocated under the old `/var/media/…` paths were dropped as
  lost files and **re-adopted automatically** under `/sagetest/media/…` as complete TV recordings
  (new IDs) through the import scan + embedded metadata: the fallback path works unaided.
- Row 8: unwritable destination → `FAILED (see log)`, source untouched, nothing left behind,
  retry queued (30 min); after fixing the folder and restarting SageTV: `resumed 1 queued
  recording(s)` → relocated. 0.1.5 makes a retry reuse a file it already placed (crash between
  place and relink) instead of creating a suffixed duplicate.
- Comskip coexistence (Commercial Detector 1.16.2, native comskip): without protection Librarian
  relocated 20 ms after comskip started and dragged its half-written `.log`/`.txt` along. 0.1.6:
  30 s floor after `RecordingCompleted`, `tmiranda.cd.api.IsThisMediaFileComskipping` via
  reflection, and a generic "postpone while any sidecar changed in the last N s" rule (default
  120 s) → `postponing …: …properties changed 29 s ago` twice, then relocation with
  `.edl .txt .log .properties`. Startup processing now waits 90 s for SageTV's own verification.

### Real streams (2026-12-31, sagetv-iptv-encoder 0.1.0)
- Two IPTV tuners registered by properties (`IPTV Tuner 1/2` → 9010/9011); XMLTV import plugin 3.1
  sideloaded (`JARs/XMLTVImportPlugin.jar`, `xmltv.properties`, `xmltv_IPTV.xmltv.properties`,
  `epg/epg_import_plugin=xmltv.XMLTVImportPlugin`); lineup "IPTV" assigned with
  `ConfigureInputForEPGDataLineup` — coexists with the Schedules Direct lineup on the fake tuners.
- 257 Pluto CA channels with guide data; a 3-minute timed recording on channel 3 →
  `MPEG2-TS[H.264 16:9 720p@30fps, AAC@48kHz Stereo]` recognised by SageTV, comskip ran,
  Librarian relocated it (hard link, 4 sidecars), Emby/Plex notified.
- Found and fixed in Librarian 0.1.8: XMLTV-imported programmes without a date carry an
  epoch-zero original air date and year "1970"; `Names.isRealDate` now treats dates within two
  days of the epoch as unknown (negative epochs, e.g. 1963, remain valid).

### IPTV tuner plugin on the test server (2027-01-01)
- `iptvtuner` 0.1.3 installed in **embedded** mode: tuners `IPTV Tuner 1/2 on 127.0.0.1:9010/9011`
  inside the sagetv-test JVM; hand-made IPTV tuner entries and `xmltv_IPTV.*` removed; the docker
  `sagetv-iptv-encoder` container is stopped (kept for remote-mode tests).
- Guide importer switched to OpenSageTV Vibe XMLTV 3.6.0 (dev manifest in the encoder repo's
  `manifest/`); provider `IPTV` id 310 from `iptvtuner.xmltv.properties`.
- Quirk: resetting a provider's `expanded_until` only works while SageTV is stopped (in-memory
  EPG state is written back on shutdown).

### Windows (SageTV 9.2.19, Win10 VM, 2027-01-01)
- Librarian 0.1.8 installed from a dev manifest with a `file:///C:/Program%20Files/...` package
  URL (build now emits `librarian-dev-windows.xml`). Roots `C:/TestMedia/TV`, `C:/TestMedia/Movies`
  (forward slashes: backslashes are eaten when set through `EvaluateExpression`).
- *Process now* relocated **49** existing favorite recordings (Charmed, The Nanny) in ~1 s, all
  via **NTFS hard links**, sidecars renamed, into existing/new show folders; a manual (timed)
  recording was correctly skipped with `handle_manual` off. No errors.
- Observation: orphan sidecars remain for segments that no longer exist
  (`Show-<id>-0.mpg.properties` when only `-1.mpg` was left) — sidecar matching is per segment.
- Operational notes: `Global.Exit()` via sagex shuts SageTV down cleanly (properties saved);
  start it again with a one-off scheduled task (principal WIN10DEV\Birch, Interactive, Highest).

### 2027-01-01 (afternoon) — IPTV-sourced recordings
- Relocations of H.264/AAC `.ts` recordings from the IPTV tuner (Pluto, Roku) work like any other;
  multi-segment recordings land as `pt1…ptN`, same-day daily shows get an airing-id suffix
  (`The Bold and the Beautiful - 2027-01-01 - 292043.ts`).
- Three Pluto recordings later showed a different episode in SageTV than in the file name/NFO:
  the guide re-import rewrote the recorded slot (schedule drift). Not a Librarian defect; the
  tuner side now keeps past programmes out of the guide. Emby/Plex playback of all relocated
  IPTV files was fine; the Vibe web client failed only on a file with backward PTS jumps
  (fixed in the tuner, 0.1.7).
- A Fresh Prince recording was filed as `(0001)/Season 0001/0001-01-01` — air date of year 0001
  from the importer; fixed in 0.1.9 (`Names.isRealDate`/`plausibleYear`).
