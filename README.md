# SageTV Librarian

**Status: design complete, implementation not started (resuming January 2027).**

SageTV plugin (id `librarian`) that lets SageTV keep doing what it does best — scheduling and
recording — while Emby and/or Plex act as watch clients on the **same** media library.

When a recording completes, Librarian relocates it from the SageTV recording folder into the
user's existing media folders using the Emby/Plex naming layout
(`Show (Year)/Season 01/Show - S01E02 - Title.ts`, `Movie (Year)/Movie (Year).ts`), while the
file **remains a fully managed SageTV TV recording** (watched state, favorites, keep-at-most,
manual delete all keep working). Emby/Plex are then nudged to scan just that path.

No SageTV core changes. No symlink/hardlink mirror trees. One mechanism, a small rules table.

## Documents

| Doc | What it holds |
|---|---|
| [docs/design.md](docs/design.md) | The agreed design: mechanism, rules, coexistence, risks |
| [docs/core-findings.md](docs/core-findings.md) | Verified facts from the SageTV source the design relies on |
| [docs/manual-reference.md](docs/manual-reference.md) | Documented SageTV V7 behaviours (disk management, archive, keep-at-most, imports, network encoding) and what each implies for the plugin |
| [docs/decisions.md](docs/decisions.md) | Why alternatives were dropped (Emby/Plex DVR backend, link mirrors, "hand-off" mode, archive default) |
| [docs/test-environment.md](docs/test-environment.md) | Isolated Unraid docker test stack (SageTV + Emby + Plex + fake tuner) and test matrix |
| [docs/next-steps.md](docs/next-steps.md) | Where to pick up |
| `local/` (git-ignored) | Environment-specific copy of the plan with real IPs/ports/pools |

## Repo layout (planned)

```
plugin/            Java SageTV plugin (manifest + sources)
unraid/            Docker templates for the test containers
docs/              Design, findings, decisions, test plan
```

The fake tuner used by the test stack is a separate project:
[jusjoken/sagetv-test-encoder](https://github.com/jusjoken/sagetv-test-encoder) (see decisions.md D11).

## License

Apache-2.0 (same as SageTV core).
