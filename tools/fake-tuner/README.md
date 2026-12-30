# fake-tuner

SageTV **network encoder** emulator for the test stack. Not implemented yet.

Speaks the same TCP line protocol OpenDCT does. Minimum command set observed in
`sage/NetworkCaptureDevice.java`:

| Command | Reply |
|---|---|
| `VERSION` | `3.0` |
| `NOOP` | `OK` |
| `PROPERTIES` | property list (can be minimal) |
| `START <name>\|[uploadID\|]<channel>\|<2*time>\|<file>\|<quality>` | `OK`; begin writing `<file>` |
| `BUFFER …` / `BUFFER_SWITCH …` | `OK` (live buffer; treat like START/SWITCH) |
| `SWITCH <name>\|<channel>\|<file>` | `OK`; close current file, start writing new one |
| `STOP [<name>]` | `OK`; kill ffmpeg |
| `GET_FILE_SIZE <file>` | current size in bytes |
| `TUNE <name>\|<channel>` / `AUTOTUNE <name>\|<channel>` | `OK` / `OK` |
| `AUTOSCAN …` / `AUTOINFOSCAN …` | `OK` |

Writer: `ffmpeg -re -f lavfi -i testsrc=size=160x90:rate=10 -f lavfi -i sine -c:v mpeg2video -b:v 150k -c:a mp2 -f mpegts <file>`

Options planned: `--port 9000`, `--tuners 2`, `--fail-after <seconds>` (simulate a tuner drop to
produce multi-segment recordings). The container must mount the recording folder at the **same
path** SageTV uses (`/var/tv`), because SageTV sends absolute paths.

SageTV side: `network_encoder_discovery=false`, add the encoder manually in Setup → Video Sources
as `<host-ip>:9000`.
