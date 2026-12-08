# Scala EE UI

One component kernel for the browser and the desktop, on Scala EE Property: the same DSL renders HTML on the server,
hydrates it in the browser, and builds JavaFX scenes. For Scala 3 on the JVM and Scala.js. It is scalajs-ui 2.0 for the
browser and scala-jfx's successor for JavaFX, both carried over onto the common kernel.

* [Getting started](docs/guide/getting-started.md), [the concepts](docs/guide/concepts.md), and the guides for
  [migrating from scalajs-ui 1.1.x](docs/guide/migrating-from-scalajs-ui.md) and
  [from scala-jfx](docs/guide/migrating-from-scala-jfx.md).
* The design and its decisions: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md); each phase's report in `docs/ui<n>/`.
* What a release contains: [`CHANGELOG.md`](CHANGELOG.md); how it is published: [`docs/release.md`](docs/release.md).

## Modules

| Artifact | Platforms | What |
|---|---|---|
| `scala-ee-ui-core` | JVM, Scala.js | The kernel, the DSL's base, the statements, context, i18n |
| `scala-ee-ui-testkit` | JVM, Scala.js | A headless backend that records native operations, a manual dispatcher |
| `scala-ee-ui-forms` | JVM, Scala.js | Form sessions over a model with typed fields and live validation |
| `scala-ee-ui-cdi`, `scala-ee-ui-rest` | JVM, Scala.js | The container in the tree; calls through the JAX-RS client |
| `scala-ee-ui-browser`, `-ssr` | Scala.js | HTML components, the DOM backend, hydration; the server render on Node.js |
| `scala-ee-ui-browser-router`, `-viewport`, `-controls`, `-forms`, `-webauthn`, `-testkit` | Scala.js | scalajs-ui's modules of the same names |
| `scala-ee-ui-javafx`, `-javafx-controls`, `-javafx-richtext`, `-javafx-terminal` | JVM, native image | The JavaFX backend and scala-jfx's modules |
| `scala-ee-ui-rules` | Scalafix | The rule set `ScalaEeUi` that migrates scalajs-ui 1.1.x sources |

## Building

sbt 2.1 with the family's snapshots in the local Ivy repository; from PowerShell:

```powershell
sbt --server "Test/testFull"
```

```powershell
$env:LLVM_BIN='C:/Program Files/LLVM/bin'; sbt --server "tier0Check; tier1Check; scanCheck; sampleCheck; markupCheck; rulesCheck; siteCheck"
```

The header of `build.sbt` lists every check and the Playwright suites. The API check of the family, MiMa and
TASTy-MiMa against the baselines of `project/compatibility-baselines.txt`, runs from Git Bash as
`scripts/verify-compatibility.sh` ([docs/compatibility.md](docs/compatibility.md)). Licence: MIT.
