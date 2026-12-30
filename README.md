# NoPthep Elinotpohue Companion

Companion mod for Elinotpohue on Minecraft 1.21.11 (Fabric, Java 21). It contains the client update receiver and an optional server command sender.

## Update flow

A server can send an `nopthep_elinotpohue:update` play payload containing:

- `url`: HTTPS URL of the Elinotpohue jar;
- `sha256`: expected SHA-256 of that jar;
- `version`: safe version string used in the file name.

The client shows a confirmation screen before downloading. The downloader:

- accepts HTTPS only and limits jars to 50 MiB;
- verifies SHA-256 and the `elinotpohue` id in `fabric.mod.json`;
- stores the verified jar as a `.pending` file outside `mods`;
- replaces the Elinotpohue jar during game shutdown or the next client initialization, keeping a `.disabled` backup;
- verifies the pending jar hash and mod metadata again before replacement.

A restart of the client is required. Downloaded code is never executed by the downloader itself.

Server command (permission level 2, sends to every connected client that declared the update channel):

```
/nopthep send <https-url> <sha256> <version>
```

The server must also have this companion mod installed. The manual client command has the same arguments:

```
/nopthep update <https-url> <sha256> <version>
```

## Crash reports

`CrashReportMixin` saves local reports under `nopthep/crashes` and marks reports containing Elinotpohue frames. Reports are not uploaded automatically.

Full in-memory hot reload is not implemented; it requires a separate Java agent and class-redefinition support.
