# plugin

Java SageTV plugin, id `librarian`. Not implemented yet — see `docs/design.md` and `docs/next-steps.md`.

Planned layout:
```
plugin/
  build.gradle              compiles against Sage.jar (from the test server's /opt/sagetv/server)
  lib/Sage.jar              not committed; copy from the test container
  src/main/java/.../librarian/
    LibrarianPlugin.java    SageTVPlugin + event subscription
    Rules.java              ordered rule matching
    PathBuilder.java        Emby/Plex naming
    Mover.java              hard-link / copy-verify-rename, sidecars
    Relink.java             videoDirectory + MediaFile.setFiles(), archive flag
    Notifier.java           Emby / Plex targeted scans with path mapping
    JobQueue.java           persisted retry queue
    Nfo.java                optional sidecar writer
  SageTVPluginsDev.xml      dev manifest dropped into the server folder
```
