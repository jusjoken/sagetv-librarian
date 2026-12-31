# Verified SageTV core findings

Checked against `google/sagetv` `master` (java/sage) on 2026-12-29/30. Line numbers are approximate.

## File naming
- `MediaFile.getDesiredSegmentFile()` (~L4023) builds recording names, always flat in the
  recording directory, suffixed with `-<airingID>-<segment>.<ext>`.
- Existing hidden properties: `extended_filenames` (use `" - "` separators, keep spaces/punctuation,
  see `createValidFilename` ~L4171) and `use_season_episode_nums_in_filenames` (inserts `SnnEnn`).
  Result: `Show - S01E02 - Episode - 12345678-0.ts`.

## Recording-directory scanning
- `Seeker.listAllFilesInVideoStorageDirs()` (~L6136) is **non-recursive** (`listFiles()` only).
  Subfolders inside a recording directory are invisible to the recovery scan.
- Recovery logic (`Seeker` ~L770-800) re-links files by parsing `-<airingID>-<seg>` from the name
  and calls `alternateMF.setFiles(...)` when the DB's file is missing.

## Relinking files
- `MediaFile.setFiles(File[] newFiles)` (~L4385) is public. Validates new files exist and are
  non-empty, requires `newFiles.length == files.size()`, renames old files to `.delete`, updates
  Wiz.bin (`logUpdate` + `check`), deletes the old files (`mstry_del_src_after`, default true).
  Used by `Ministry` (transcoder) for exactly this purpose.

## Space accounting / deletion
- `MediaFile.videoDirectory` (package-private `String`, persisted) decides which `VideoStorage`
  a file belongs to: `Seeker.getStorageForFile()` (~L3227), `VideoStorage.getUsedVideoDiskspace()`
  (~L6939). Disk-pressure deletion loops are per storage (~L3183, ~L3453).
- `Seeker.enforceKeepAtMost()` (~L2971) is storage-independent; skips `archive`d files,
  manual records, do-not-destroy and stationID==0 files.

## Archive ("Moved to Library")
- `MoveFileToLibrary` / `MoveTVFileOutOfLibrary` (`api/MediaFileAPI.java` ~L755-785) only toggle
  `MediaFile.archive` (`simpleArchive()` / `simpleUnarchive()`); no physical move.

## Recording → library folder (core precedents)
- Favorite **auto-convert with destination directory**: `Ministry` (~L300-460) transcodes to
  `dest/<name>.tmp`, renames, `Seeker.addIgnoreFile()`, then `Wizard.addMediaFile(newFile, "", ACQUISITION_MANUAL)`,
  copies metadata property-by-property (also writes the `.properties` sidecar), and
  `setInfoAiring(wiz.addAiring(originalShow, ...))` so the new library file points at the same Show.
  Copies the archive flag. Original deleted if "delete original" set.
- **Embedded metadata**: on `RecordingCompleted`, `MpegMetadata.addMediaFileMetadata()` embeds the
  full Show/Airing metadata **including `ExternalID`** (`seeker/mpeg_metadata_embedding`, default on).
- **TV conversion on import**: `MediaFile.checkForTVFileConversion()` (~L3328) converts imported
  files whose ExternalID starts with `EP SH SP MV DT IE IM` into `MEDIAFILE_TV`
  (`enable_converting_imported_videos_to_tv_recordings`, default on). Metadata may also come from a
  `<file>.properties` sidecar (`MediaFile` ~L2681-2716; keys in `media/format/MediaFormat.java`:
  `Title EpisodeName Description Year OriginalAirDate SeasonNumber EpisodeNumber ExternalID ...`).

## Plugin API
- `sage.SageTVPlugin extends SageTVEventListener`; `sageEvent(String name, Map vars)`;
  subscribe via `SageTVPluginRegistry.eventSubscribe(listener, eventName)`.
- Events (`plugin/PluginEventManager.java`): `RecordingCompleted`, `RecordingStopped`,
  `RecordingStarted`, `RecordingSegmentAdded`, `MediaFileRemoved`, `MediaFileImported`,
  `WatchedStateChanged`, `FavoriteAdded/Modified/Removed`, `PlaybackFinished`, ...
  Event var key for the file: `MediaFile`.
- Plugins run in the server JVM and may call `sage.*` internals (sagex, Phoenix do).

## Network encoder protocol (implemented by sagetv-test-encoder)
- `NetworkCaptureDevice` sends `START <name>|[uploadID|]<channel>|<2*time>|<file>|<quality>`,
  `STOP`, `GET_FILE_SIZE <file>`, `SWITCH`, `TUNE`, `AUTOTUNE`, `AUTOSCAN`, `AUTOINFOSCAN`,
  `BUFFER`, `BUFFER_SWITCH`, `NOOP`, `VERSION`. Discovery is UDP broadcast on `discovery_port`
  (8270) / 8271; disable with `network_encoder_discovery=false`.

## Emby / Plex / Jellyfin facts gathered
- Emby removed the `ILiveTvService` backend-plugin interface between 4.7.0.31 and 4.7.0.32; only
  `ITunerHost` (Emby records) remains. Emby reads Kodi NFO; supports date-based episode names;
  `POST /Library/Media/Updated` for targeted scans.
- Plex has no DVR backend API; only tuners (HDHomeRun or emulated). "Plex NFO" agents since
  PMS 1.43.1; legacy agents hidden from 1.43.0; `…/library/sections/{id}/refresh?path=` since 1.20.
- Jellyfin still has `ILiveTvService` (recordings via `IChannel`), if a backend plugin is ever wanted.

## Event ordering at end of recording (Seeker.endRecord, ~L2715-2755)
`thisIsComplete()` → `RecordingStopped` posted (always, incl. partials) → if complete: file export
plugins, `setAcquisitionTech`, **MPEG metadata embedding into the file**, then `RecordingCompleted`.
Plugin events are delivered asynchronously on `PluginEventQueue`. Consequence for Librarian: act on
`RecordingCompleted` for complete recordings (file is final by then); use `RecordingStopped` only for
partials, after a grace period.
