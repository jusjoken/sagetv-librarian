# SageTV Librarian plugin

Plugin id `librarian`. Relocates completed SageTV recordings into Emby/Plex-layout media folders
and relinks them in SageTV's database so they remain managed TV recordings (watched state,
favorite link, keep-at-most all preserved), then notifies Emby and/or Plex.

## Build

```sh
cp /path/to/sagetv/server/Sage.jar lib/     # not redistributed; any 9.1.6+ Sage.jar works
JAVA_HOME=/path/to/jdk11 ./gradlew test manifest
```

Outputs `build/dist/librarian-<version>.zip` (JAR package) and `build/dist/librarian-dev.xml`
(dev manifest pointing at `/opt/sagetv/server/SageTVPluginsDev.d/packages/`). `deploy.sh`
copies both to a server over SSH and installs/upgrades through the sagex API.

## How it works

1. Subscribes to `RecordingCompleted` and `RecordingStopped`; each media file is queued
   (persisted in `librarian/queue`) and processed after the configured delay. A startup sweep
   and the *Process now* button queue every matching recording still in a recording directory.
2. `Planner` applies the rules: movies → movie folder; favorites / manual / other recordings →
   TV folder according to the toggles; favorites with SageTV automatic conversion are left
   alone; multi-segment recordings are skipped (for now).
3. Destination: existing show folder in the TV root is reused when its name matches the title
   (ignoring `(Year)` and `{tvdb-…}` tags); otherwise `Title` or `Title (Year)`.
   `Season NN/Title - SnnEnn - Episode.ext`, or `Season YYYY/Title - YYYY-MM-DD - Episode.ext`
   when there is no season/episode; movies `Title (Year)/Title (Year).ext`.
4. `Mover.place` hard-links when possible, otherwise copies to a hidden `.partial` file, fsyncs,
   verifies the size and renames. The source is never touched by Librarian.
5. `Relinker` sets `MediaFile.videoDirectory` to the new folder (so the file leaves recording
   directory space accounting immediately) and calls `MediaFile.setFiles(...)` — the same core
   routine Favorite auto-conversion uses — which swaps the path in Wiz.bin and deletes the old
   file. If the core refuses, the copy is removed and nothing changed.
6. Sidecars (`.properties .edl .txt .srt .jpg …`, both `name.ext.sfx` and `name.sfx` styles)
   are moved, the archive flag is applied if the rule says so, then Emby
   (`POST /emby/Library/Media/Updated`) and Plex (`/library/sections/{id}/refresh?path=`) are
   notified using the path mappings.

## Settings (Plugin Manager → SageTV Librarian)

| Setting | Default | Notes |
|---|---|---|
| Enabled | on | |
| Dry run | **on** | Logs the planned move only. Turn off once paths are right. |
| TV / Movie library folder | – | As seen by SageTV. Must not be recording directories (validated). |
| Relocate favorites / manual / other | on / off / off | |
| Archive relocated TV / movies | off / off | Effectively one-way (un-archive → manual recording). |
| Delay (minutes) | 0 | Let comskip etc. finish first. |
| Scan recording folders at startup | off | |
| Emby URL / API key / path mapping | – | `sagePath=embyPath;…` |
| Plex URL / token / path mapping | – | `sagePath=plexPath;…` |
| Process now | button | Sweep now (respects dry run). |
| Last activity | read-only | |

All settings live in `Sage.properties` under `librarian/`. Log lines are prefixed `[Librarian]`
in `sagetv_0.txt`.
