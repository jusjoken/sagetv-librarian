# Decisions

Short ADR-style log. Newest last.

## D1 — Do not pursue "SageTV as a recording device for Emby/Plex"
Emby 4.7.0.32+ has no backend plugin interface (`ILiveTvService` removed); only `ITunerHost`,
where Emby does the recording. Plex has no DVR plugin API at all. Both would invert the goal
(SageTV schedules/records). Jellyfin would be possible but is not a target. **Dropped.**

## D2 — Do not build a symlink/hardlink mirror tree
Prior tools (`jdeath/SageToEmby`, `ai7/sagetv-for-plexmediacenter`, Phoenix Plex channel) used
mirrors or channels; users reported fragility (orphans, broken links, duplicate names) and none
are maintained. **Dropped** in favour of relocating the real file.

## D3 — Do not change SageTV core naming
Writing the hierarchy at record time would touch segment naming, the non-recursive recovery
scan and would expose in-progress files to Emby/Plex. **Plugin only.**

## D4 — Single mechanism; no separate "hand-off" mode
A "hand-off" mode (new MediaFile + new Airing, as auto-convert does) only adds the archive bit,
which Mode M can set via `MoveFileToLibrary`. Everything else it does is re-creating what keeping
the original MediaFile preserves for free. Hand-off logic survives only as the failure fallback.

## D5 — Archive flag defaults to off for all rules (movies included)
Relocation must not silently override per-favorite keep-at-most / auto-delete settings;
relocated files are already safe from disk-pressure deletion. Archive is an explicit per-rule override.

## D6 — Test stack: isolated docker containers on Unraid, bridge networking
Live SageTV/Emby/Plex run host-mode on the same box; test containers use bridge with remapped
ports and their own share. Bridge (not br0) because br0 containers cannot reach the host IP by
default, which would break plugin → Emby/Plex notifications.

## D7 — Fake tuner instead of sharing real tuners
A small network-encoder emulator records ffmpeg `testsrc` TS streams so every scheduled favorite
"records" without touching live tuners or OpenDCT.

## D11 — Reuse jusjoken/sagetv-test-encoder as the fake tuner
An encoder already exists: <https://github.com/jusjoken/sagetv-test-encoder> (Java 8+, Gradle,
Apache-2.0; v2 protocol `VERSION/NOOP/TUNE/AUTOTUNE/START/GET_FILE_SIZE/GET_SIZE/STOP`; ffmpeg
`testsrc2` + silence → MPEG-2/MP2 TS; path containment; proven against a real SageTV). Writing a
second emulator here was dropped. The Librarian repo only references it. Changes needed live in
that repo: configurable bind address (it binds `127.0.0.1` today; the container needs `0.0.0.0`),
a `Dockerfile` (JRE + ffmpeg), optional `--fail-after <seconds>` for the multi-segment case.
Done 2026-12-31 (plus `--map` path rewriting so a SageTV on another host, e.g. a Windows VM
recording to an SMB share, can use the same container; comma-separated ports = several tuners in
one process; image `ghcr.io/jusjoken/sagetv-test-encoder`). `SWITCH`/`BUFFER` are not needed
because SageTV falls back to STOP/START for v2 encoders without fast-switch.

## D8 — Pin the test Emby to the live Emby version
Coexistence testing should match what the user actually runs; `latest` is not used.

## D9 — Public repo, environment details kept out
Real IPs, container names, pool names, tokens live in git-ignored `local/`.

## D10 — The plugin neither requires nor sets `extended_filenames` / `use_season_episode_nums_in_filenames`
Destination names are built from Show/Airing metadata with the plugin's own sanitizer, so the
original flat filename is irrelevant. Those core properties only cosmetically rename files that
stay in the recording folder (still suffixed `-<airingID>-<seg>`), and `extended_filenames`
changes `createValidFilename` globally (thumbnail/EPG asset names, every future recording).
A plugin must not silently flip global core behaviour. Users may still set them by hand for nicer
flat names; the plugin treats them as unrelated.

## D12 — Seed the test SageTV from an existing plugin-equipped server dir
A fresh `sagetvopen` container has no web UI and can only be configured with a Placeshifter or
MiniClient. The test server was seeded from an existing (non-production, tuner-less) server dir
that already had Jetty, the Vibe web client, Phoenix, BMT and sagex installed, with caches
excluded and `network_encoder_discovery`, `seeker/video_storage`, `seeker/archive_directory`
edited while stopped. Guide data comes from the user's own Schedules Direct account entered in
the test server UI; the fake tuners are registered by properties, not discovery, so no other
SageTV on the LAN can pick them up.

## D13 — Multi-segment recordings default to `parts`
`MediaFile.setFiles` requires the same number of segments, so segments cannot be collapsed while
keeping the MediaFile. Relocating them as `… - pt1`, `… - pt2` keeps SageTV playback seamless,
Plex stacks the parts into one episode, Emby shows the first part. `skip` (leave in the recording
folder) is the alternative; silently never appearing in Emby/Plex was judged the worse surprise.

## D14 — Real streams for the soak test come from a new IPTV encoder, not OpenDCT
OpenDCT's generic HTTP device needs hand-edited properties, has no M3U support and is in
maintenance mode. `sagetv-iptv-encoder` (own repo, derived from the test encoder) takes an M3U or
an XMLTV + URL template, keeps channel numbers stable, records with ffmpeg through a pipe so
stream hiccups never halt a SageTV recording, and serves a numbered guide for the XMLTV import
plugin. It doubles as a user-facing plugin later.
