# Unraid templates for the test stack

Copy the XML files to `/boot/config/plugins/dockerMan/templates-user/` (prefix `my-`), replace
`[UNRAID-IP]` and `[SHARE]` (e.g. `/mnt/user/sagetest`), then Docker → Add Container → pick the
template. All four run on **bridge** networking with remapped ports so they can coexist with
live SageTV/Emby/Plex containers in host mode.

| Template | Ports | Notes |
|---|---|---|
| `sagetv-test.xml` | 8180 (web), 42124, 7918 | `sagetvopen/sagetv-server-java11`; not privileged; no `/mnt/user` mount. A fresh install has **no web UI** (Jetty + web client are plugins) — either configure with a Placeshifter/MiniClient or seed `appdata/sagetv-test/server` from an existing server dir (see test-environment.md). |
| `sagetv-test-encoder.xml` | 9000, 9001 | `ghcr.io/jusjoken/sagetv-test-encoder`; two tuners; `--user 99:100`; mounts the recordings share at `/var/tv` (same path as sagetv-test). |
| `emby-test.xml` | 8196 | pinned to the live Emby tag. |
| `plex-test.xml` | 33400 | needs `PLEX_CLAIM` on first start (token from plex.tv/claim, 4-minute validity); `ADVERTISE_IP=http://[UNRAID-IP]:33400/` because bridge mode. |

Registering the fake tuners without network-encoder discovery: with the container stopped,
append `mmc/encoders/<id>/…` blocks to `Sage.properties` (`device_class=NetworkEncoder`,
`encoding_host=<ip>\:<port>`, `video_capture_device_name=Fake Tuner N`,
`fast_network_encoder_switch=false`, `capture_config=8192`, crossbar type 100, `tuning_mode=Cable`).
`<id>` is Java `String.hashCode()` of `"<name> on <ip>:<port>"`. A full block is in
`docs/test-environment.md`.
