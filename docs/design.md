# Design

## Goal

A SageTV user keeps SageTV for scheduling/recording and adds Emby and/or Plex as watch clients
for some household members. Recording folders and media folders are **separate** (the normal
setup). SageTV recordings must appear in Emby/Plex with correct show/season/episode or movie
identity, and SageTV must keep owning the files.

## Mechanism (single mode)

Trigger: `RecordingCompleted` plugin event, plus a startup sweep and a manual "process now" API.

1. **Match rules** (ordered). Rule fields: matcher (movie / favorite / category / default),
   destination root, `archive` flag (default **off**), delay, sidecar handling, NFO on/off.
2. **Compute the destination path**
   - TV with S/E: `<root>/Show Title (Year)/Season NN/Show Title - SnnEnn - Episode Title.ext`
   - TV without S/E: `<root>/Show Title/Season <year>/Show Title - YYYY-MM-DD - Episode Title.ext`
     (original air date; fall back to record date)
   - Movie: `<root>/Title (Year)/Title (Year).ext`
   - Names are built from Show/Airing metadata with the plugin's own sanitizer (Emby/Plex/Windows
     illegal characters). The plugin does not read or depend on SageTV's original filename or the
     `extended_filenames` / `use_season_episode_nums_in_filenames` properties (decisions.md D10).
3. **Safe move**
   - Same filesystem: hard link to the final name.
   - Otherwise: copy to `.<name>.partial` (hidden, unknown extension → ignored by Emby/Plex), fsync,
     verify size, rename to the final name.
   - Move sidecars with it: `.edl .txt .log .srt .properties .jpg`.
4. **DB update** (in this order)
   1. Set `MediaFile.videoDirectory` to the destination root → the file leaves recording-folder
      space accounting and disk-pressure deletion.
   2. `MediaFile.setFiles(new File[]{dest})` → same MediaFile, same Airing. Watched state, favorite
      link, keep-at-most and `MediaFileRemoved` behaviour are untouched. The old name is removed by
      `setFiles` itself.
   3. If the rule says `archive`: `MoveFileToLibrary` (public API).
5. **Metadata & notify**
   - Optional `.nfo` (Emby reads natively; Plex via the "Plex NFO" agents, PMS ≥ 1.43.1).
   - Emby: `POST /Library/Media/Updated` with the Emby-side path.
   - Plex: `GET /library/sections/{id}/refresh?path=<plex-side dir>`.
   - A SageTV-path → Emby/Plex-path mapping table handles different container mounts.
6. **Job queue** persisted in plugin properties: resume after restart, retry on destination full,
   never delete the source before the DB update succeeded.

### Fallback (not a user-facing mode)
If `setFiles()` fails (segment count mismatch, DB lock), leave the file at the destination with a
`.properties` sidecar and let SageTV's import scan adopt it. Because recordings carry an embedded
`ExternalID`, the import converts it back into a TV file. This is exactly what users of
"auto-convert to destination" or SJQ+BMT get today.

## Core option mirrored in Configure
*SageTV: found recordings count as* (`recordings` | `imported videos`) reads and writes SageTV's own
`enable_converting_imported_videos_to_tv_recordings` for convenience. It governs only recordings
SageTV *finds* in import directories during a scan; files Librarian relocates keep their MediaFile
and therefore stay recordings under either value. A plugin reset leaves it untouched.
UI note: Gemstone/Phoenix flows list recordings and video-library files together, so relocated
recordings appear next to other media there as-is (verified with *Banjo Playing Deputy*); in the
default STV / miSageTV they remain under SageTV Recordings.

## Archive flag policy

Default **off** for every rule. Relocation changes *where* a file lives, not its lifecycle; the
user's per-favorite keep-at-most / auto-delete settings remain the single source of truth.
After relocation nothing but those rules (or a manual delete) can remove the file, because
disk-pressure deletion is per recording folder and the file no longer belongs to one.
`archive` is an explicit per-rule override that additionally exempts the file from keep-at-most.

Caveat (manual p. 49): when a recording is *un*-archived **from the SageTV UI** it is marked as a
Manual Recording, which is never auto-deleted (the core API `MoveTVFileOutOfLibrary` does not do
this — verified). Librarian never un-archives on the user's behalf; the help text warns that
turning a rule's `archive` flag off later does not un-archive files already archived.

## Rules — suggested defaults

| Order | Matcher | Destination | archive |
|---|---|---|---|
| 1 | movie (`IsMovie` / `MV…` id) | `<Movies root>` | off |
| 2 | favorite | `<TV root>` | off |
| 3 | everything else (manual, one-offs) | leave in recording folder | – |

## Coexistence with existing user setups

- **Favorite auto-convert** configured → Librarian defers (skip, or act after conversion finishes).
- **Comskip Monitor / SJQ** → configurable delay or wait-for-`.edl`; move sidecars; expose a
  "process now" API so SJQ users can sequence it explicitly.
- **Media roots that are also SageTV import directories** (typical) → the relocated path is already
  in the DB, so the import scan treats it as accounted; no duplicates. Must hold under both values
  of the Video Browser option "recorded files found in import directories are recordings / imported
  videos" (manual p. 97, the UI for `checkForTVFileConversion`) — test-matrix row 13.
- **`seeker/use_errant_dir`** (manual App. A): recordings SageTV cannot reconcile go to an errant
  subfolder or are imported as videos. Crash-mid-move recovery must finish or roll back before the
  next recovery scan so a half-moved file is never classified as errant.
- **Multi-segment recordings** → setting `multi_segment`: `parts` (default; relocated as `- pt1`,
  `- pt2`… with the same segment count so `setFiles` accepts it; Plex stacks them, Emby shows the
  first part) or `skip`. Concatenation would need a new MediaFile and is not planned for v0.1.
- **Deletes from Emby/Plex** → SageTV's lost-file handling removes the DB entry at the next scan.
  Document it, or advise disabling deletion for Emby/Plex users.
- **Previously hand-moved files** → optional "adopt existing" pass (phase 3).

## Risks (highest first)

1. Internal (non-`sage.api`) calls: `setFiles`, `videoDirectory`. Stable since the 2015 open-source
   release and used by core itself; wrap them and keep the fallback.
2. Ordering with post-processing chains (comskip/SJQ/auto-convert) — historically the main source
   of user pain; solved by explicit ordering rules and deferral.
3. Cross-filesystem move failures (space, permissions, Unraid cache/mover) — queue + verify + never
   delete source early.
4. Multi-segment recordings — rare, needs a declared policy.
5. Windows — file locks on move; path mapping simpler.

## Out of scope (for v1)

- Emby/Plex watched-state → SageTV sync (webhooks; likely v2).
- SageTV as a DVR backend for Emby/Plex (see decisions.md — not possible on current Emby/Plex).
