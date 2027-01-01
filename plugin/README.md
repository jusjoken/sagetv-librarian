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

## Settings (Plugin Manager → SageTV Librarian → Configure)

The settings screen shows only short help; the full meaning of each setting is here.

| Setting | Default | Details |
|---|---|---|
| Enabled | on | Master switch. Recordings queued while off are processed when re-enabled. |
| Dry run (log only) | **on** | Logs `DRY RUN would relocate …` and moves nothing. Leave on until the folders, mappings and a first dry-run sweep look right. |
| TV library folder | – | Root of the Emby/Plex TV library **as SageTV sees it**. Episodes go to `<root>/Show/Season NN/Show - SnnEnn - Episode.ext`; without season/episode numbers to `<root>/Show/Season YYYY/Show - YYYY-MM-DD - Episode.ext`. An existing show folder is reused when its name matches the title (ignoring `(Year)` / `{tvdb-…}`). Must not be a SageTV recording directory (validated; warnings in the log). |
| Movie library folder | – | Root of the movie library as SageTV sees it. Movies go to `<root>/Title (Year)/Title (Year).ext`. |
| Relocate favorite recordings | on | Completed favorite recordings are relocated. Favorites with SageTV *automatic conversion* configured are always left to SageTV. |
| Relocate manual recordings | off | Also manual and timed recordings. |
| Relocate other recordings | off | Also intelligent recordings and live-TV leftovers. Usually off. |
| Archive relocated episodes / movies | off / off | Marks relocated files archived (`IsLibraryFile`): never auto-deleted, exempt from keep-at-most. Your favorites' keep-at-most / auto-delete rules otherwise stay in charge of relocated files exactly as before. Turning archive off later does not un-archive files already archived; un-archiving from the SageTV UI turns a recording into a manual recording. |
| Delay before relocating (minutes) | 0 | Extra wait after `RecordingCompleted` (there is always a 30 s floor). Sidecars present at relocation time (`.edl .txt .log .srt .properties .jpg …`) move with the recording. |
| Wait while sidecars change (seconds) | 120 | Postpones while any sidecar of the recording was modified within this window, so comskip/SJQ outputs are complete before the move. If Commercial Detector is installed its API is also asked whether the recording is queued or being processed. 0 disables the sidecar check. |
| Split recordings (several files) | `parts` | Recordings SageTV split after a tuner halt or restart. `parts`: relocated as `… - pt1.ext`, `… - pt2.ext` (Plex stacks them into one episode; Emby shows part 1). `skip`: left in the recording folder. |
| Write .nfo metadata files | off | Writes a Kodi-style `<video>.nfo` (title, plot, aired date, season/episode, runtime, genres, cast, SageTV external id) next to each relocated file and a `tvshow.nfo` (title, genres, tvdb id when a Phoenix/BMT sidecar has one) in the show folder if none exists. Lets Emby (NFO reader) and Plex (NFO agents, PMS ≥ 1.43.1) show guide metadata for programmes they cannot match online, e.g. date-named shows. |
| Scan recording folders at startup | off | At startup, queue every completed recording still in a recording directory that matches the rules. Useful once after install, or leave on to catch recordings finished while SageTV was down. |
| Emby server URL / API key | – | `http://host:8096`; key from Emby → Settings → Advanced → API Keys. Empty URL disables Emby notifications. |
| Emby path mapping | – | `sagePath=embyPath` pairs separated by `;`, longest prefix wins, e.g. `/var/media/TV=/data/tvshows;/var/media/Movies=/data/movies`. Empty when Emby sees the same paths as SageTV. |
| Plex server URL / token | – | `http://host:32400`; the server's `X-Plex-Token` (Plex support: *Finding an authentication token*). Empty URL disables Plex notifications. |
| Plex path mapping | – | Same format, e.g. `/var/media/TV=/tv;/var/media/Movies=/movies`. The plugin looks up the Plex library section containing the mapped folder and refreshes just that folder. |
| Process now | button | Queue every matching completed recording now (honours dry run). |
| Last activity | read-only | `HH:mm relocated <file>`, `HH:mm dry run: <file>`, `HH:mm FAILED (see log) <file>` or `HH:mm scan queued N recording(s)`. Details in `sagetv_0.txt`, lines tagged `[Librarian]`. |

All settings live in `Sage.properties` under `librarian/`.

## What it does when SageTV deletes a relocated recording

Keep-at-most, disk-space management, a user delete in SageTV or a file deleted through Emby/Plex
all end in SageTV's `MediaFileRemoved`. Librarian then removes leftover sidecars and sends Emby a
`Deleted` update and Plex a folder refresh, so neither keeps a stale entry.
