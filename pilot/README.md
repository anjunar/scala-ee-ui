# UI3's pilot: JCommander on scala-ee-ui-javafx

Phase UI3's acceptance (docs/ARCHITECTURE.md 19.2, 22.1) is JCommander's suites and its native image on this port.
JCommander's checkout (`C:\Users\Patrick\IdeaProjects\jcommander`) is only read; the pilot runs on two copies here.

| Folder | What |
|---|---|
| `jcommander-baseline/` | The checkout's working tree of 2026-12-07 (commit `e9c8bdb` with the owner's uncommitted changes of that day), unchanged, on scala-jfx 0.1.0-SNAPSHOT. The baseline of B-UI6's JCommander rows |
| `jcommander/` | The same tree, ported to scala-ee-ui 1.0.0-SNAPSHOT and scala-ee-property 1.0.0-SNAPSHOT |
| `jcommander.patch` | `diff -ruN jcommander-baseline jcommander`, sources only (23 files): what the port changes |

The two copies are not in the repository (`.gitignore`): they are another repository's sources. Since the baseline is a
working tree and not a commit, it cannot be had back from git alone; to make both again from the checkout as it is, in
PowerShell in this folder:

```powershell
robocopy ..\..\jcommander jcommander-baseline /E /XD target .git .bsp .sbt .idea .metals .bloop
robocopy ..\..\jcommander jcommander /E /XD target .git .bsp .sbt .idea .metals .bloop
```

and in Git Bash: `cd jcommander && patch -p1 < ../jcommander.patch`. A checkout that has moved on since may need the
patch's hunks by hand.

## Building and checking

The port needs this repository's modules in `~/.ivy2/local`: `sbt --server publishLocal` in the repository's root.
Then, in each copy:

```powershell
sbt --server "Test/testFull"         # 127 passed, 1 canceled (the symlink test), on both
sbt --server "cdiValidate"           # 103 beans, 0 errors, on both
$env:CMAKE = "C:\Users\Patrick\IdeaProjects\jcommander\target\native-tools\cmake-3.31.6-windows-x86_64\bin\cmake.exe"
sbt --server "nativeImageSmoke"      # target\native\JCommander.exe; "smoke test passed"
```

The native library is built with cmake from the checkout's own tool folder; `CMAKE` must be set in the shell that
starts the sbt server, and a restarted server needs it again. A run of the application needs `--config` with a file
in a temp folder, so that the owner's own config is not touched; `bench/b-ui6.ps1` does that.
