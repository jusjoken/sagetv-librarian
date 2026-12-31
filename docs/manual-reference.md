# SageTV V7 User's Guide — behaviours relevant to Librarian

Source: *SageTV User's Guide* (V7.0, June 2011, 314 pp). Page numbers are the manual's own.
These are the documented, user-visible behaviours the plugin must respect; `core-findings.md`
holds the matching source-level facts.

## Recording storage and disk management (Appendix C, pp. 260–262; General Settings p. 181)
- SageTV manages space per **Video Recording Directory**. Each directory has a diskspace rule:
  *Use All*, *Use Only N GB*, or *Leave Free N GB*. Available space = free space minus the reserve.
- Next recording goes to the directory with the most available space (*Optimize for Space*, default)
  or is spread across directories (*Optimize for Bandwidth*).
- When out of space SageTV deletes by priority, oldest first within a tier:
  1. Manual Recordings and Favorites with AutoDelete off — **never** auto-deleted
  2. Favorites with AutoDelete on
  3. Intelligent Recordings
  4. Watched shows
  5. Live TV
  6. Don't Like
- **Archived recordings are never automatically deleted.**
- Recommendation: at most one video directory per drive/partition, otherwise free-space reporting
  is double-counted.

**Librarian implication:** a relocated file must stop counting against its recording directory
(`videoDirectory` update), and the destination media root must *not* be a recording directory,
otherwise SageTV would start disk-pressure deletion inside the user's media library.

## Archived vs. current recordings (Recording Detail, p. 48; group actions p. 51)
- "Archived" toggles status only — *"The location for the recording file will not be changed on
  the computer's disk drive."*
- Un-archiving marks the recording as a **Manual Recording** so it is not deleted soon after.
- SageTV Recordings menu filters: Current (non-archived) / Archived / both.

**Librarian implication:** archive is purely a lifecycle flag (matches decision: archive off by
default, per-rule override). Users who un-archive a relocated file get a Manual Recording — fine,
nothing to handle.

## Favorites: AutoDelete and Keep At Most (Favorite Details, p. 74)
- AutoDelete *Automatic*: SageTV may delete as needed. *Manual*: never deleted automatically.
- Keep At Most (0 = unlimited, max 63): with AutoDelete Automatic the oldest is deleted when the
  limit is exceeded; with Manual, SageTV **stops recording** new airings at the limit.

**Librarian implication:** keep-at-most is per-favorite and location-independent; relocating a
file leaves the favorite's rules as the source of truth (test-matrix row 4).

## Media Center Import Directories (Wizard step MC1 p. 152; General Settings p. 181; Video Browser p. 94–95)
- Import directories are scanned recursively for already-existing media; *Automatic Library
  Rescan Frequency* (hours, 0 = startup/manual only); *Refresh Imported Media* forces a scan.
- Video Browser option: *"Choose whether recorded files found by SageTV in video import
  directories should be considered to be recordings or imported videos."* Recordings appear on the
  SageTV Recordings menu, imported videos in the Video Browser.
- *Allow Video Deletion* can be disabled for the video browser to protect imported files.
- Advanced Settings (p. 199): *Rescan Existing Library Files* re-runs format detection on the
  whole library.
- Suggested folder layout for imports is free-form (`<root>/<Genre>/<Title>/<file>` + `folder.jpg`);
  SageTV imposes no naming scheme, so Emby/Plex layout is acceptable to it.

**Librarian implication:** the media roots will normally also be import directories. Because the
relocated file keeps its MediaFile entry, a rescan must not create a duplicate; the fallback
(adopt-via-import) relies on the "treat recorded files as recordings" option being left at its
default. Document this setting for users.

## Delete behaviour (Recording Detail p. 47; Video Browser)
- Delete on a recording offers: delete / delete and mark Don't Like / cancel. Deleting an imported
  video (*Delete this Imported File*) removes it from SageTV and from disk.
- *Delete Live TV files when not using Intelligent Recording* (Customize Settings, p. 204)
  controls auto-cleanup of live-TV files.

**Librarian implication:** relocated files remain recordings, so deletion goes through the
recording path and SageTV deletes the file at its new location.

## Network encoding (Appendix G, p. 276)
- Server side: `network_encoder_discovery=true`; encoder side: `enable_encoding_server=true`.
- Ports: server listens UDP **8271** for discovery replies; encoders listen TCP **6969**.
- The legacy *SageTVRecorder* path is deprecated.

**Librarian implication (test env):** the fake tuner speaks this protocol; `sagetv-test` must run
with `network_encoder_discovery=false` and have the tuner added manually by host:port so the test
server never discovers live OpenDCT/network encoders.

## Plugin Manager (pp. 114–119)
- Plugins are installed/configured from the Plugin Manager; each plugin exposes a configuration
  screen driven by its `SageTVPlugin` config API. Sharing customizations is done via the plugin
  repository manifest (Appendix H, p. 285).

**Librarian implication:** rules table, path mappings and credentials should be exposed through
the standard plugin configuration API so they are editable from the STV and the web UI.
