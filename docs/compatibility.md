# Compatibility of Scala EE UI releases

What a release promises its users, and how the build checks it, as in the family's other members (Scala EE Reflection's
`docs/guide/compatibility.md`, CDI's and Validation's `docs/compatibility.md`). ARCHITECTURE 18 names the check: "The
API check of the family guards the published surface from 1.0 on".

## 1. The rule

From 1.0.0 on, versions follow semantic versioning (`versionScheme := "early-semver"`):

* a **patch** release (1.0.1) fixes defects and changes no API;
* a **minor** release (1.1.0) may add API, for example the Android and iOS modules, and stays binary and TASTy
  compatible with every earlier 1.x release;
* a **major** release (2.0.0) may break compatibility.

Scala EE UI 1.x is built on the family's 1.x releases (Property, Reflection, Validation, CDI, the JSON Mapper, JAX-RS).
A release names the releases it was built and tested with; their later 1.x releases are compatible by their own rules.

**The artifacts of one release go together.** The modules call each other's `private[ui]` members (the kernel's
internals that the browser, JavaFX and forms modules build on), which neither tool can hold to a promise across
artifacts. An application uses the same version of every Scala EE UI artifact; when its dependencies evict one to a
later version, it raises the others to that version too.

## 2. What is API

| Artifact | API | Checked by |
|---|---|---|
| `scala-ee-ui-core`, `-testkit`, `-forms`, `-cdi`, `-rest` (JVM, Scala.js) | yes | MiMa and TASTy-MiMa (JVM), TASTy-MiMa (Scala.js) |
| `scala-ee-ui-browser`, `-ssr`, `-browser-webauthn`, `-browser-router`, `-browser-viewport`, `-browser-controls`, `-browser-forms`, `-browser-testkit` (Scala.js; since 1.2 the JVM) | yes | TASTy-MiMa (Scala.js); MiMa and TASTy-MiMa (JVM) from the baseline 1.2.0 on |
| `scala-ee-ui-remote` (JVM, Scala.js; since 1.2) | yes: `LivePage`, `RemoteProtocolException`, and for a display `LivePageView` with `Handover` (its `Senses`, `Protocol` and gestures are not); the rest is `private[ui]`, and the protocol between server and player is no API, both come from one version | as the row above, from the baseline 1.2.0 on |
| `scala-ee-ui-remote-testkit` (JVM; since 1.2) | yes: `Screen` | MiMa and TASTy-MiMa, from the baseline 1.2.0 on |
| `scala-ee-ui-javafx`, `-javafx-controls`, `-javafx-richtext`, `-javafx-terminal` (JVM) | yes | MiMa and TASTy-MiMa |
| `scala-ee-ui-rules` (Scala 2.13) | no binary API: an application names the rule `ScalaEeUi` in its Scalafix configuration and compiles nothing against it; the rule's name and what it rewrites are the promise | `rulesCheck` |

The Scala Native rows of the core and the test kit are not published.

## 3. The checks

* **MiMa and TASTy-MiMa** against every version of `project/compatibility-baselines.txt`:
  `scripts/verify-compatibility.sh`. TASTy-MiMa runs through Scala EE Reflection's port of sbt-tasty-mima's task to
  sbt 2 (`project/TastyMima.scala`, as CDI and Validation took it over). Both compare the JAR, what is published.
* **Not checked:** Reflection's generated code, its metadata classes `C$$Reflection` and the package
  `com.anjunar.scalaee.reflection.generated` (no caller refers to them; Reflection's ABI version governs them), and the
  `private[ui]` members, which are private to the artifacts for TASTy-MiMa (`tastyMiMaArtifactPrivatePackages`) and
  whose Scala visibility MiMa reads.
* **The generated TASTy files.** MiMa reads the TASTy file that a class file names, so the JVM JARs of `-forms`, `-cdi`
  and `-rest`, which Reflection describes, keep the TASTy files of the generated metadata classes that Reflection's
  plugin leaves out elsewhere (`keepGeneratedTasty` in `build.sbt`, as Scala EE CDI's RR-35 asks of Reflection).

Until 1.0.0 is published there is no released baseline. The script then builds the baseline from the last commit (or,
with `--baseline-dir`, from a directory) and publishes it into a scratch Ivy home as version 1.0.0: that proves the
wiring, not the compatibility of a release. Once the tag `v1.0.0` exists, the baseline is built from it; once 1.0.0 is
on Maven Central, `--use-published` resolves it from there. The siblings' artifacts, which this build resolves from the
local Ivy repository until the family is on Maven Central, are copied into the scratch Ivy home first.

## 4. After a release

A published 1.x release adds its version to `project/compatibility-baselines.txt`, so that later releases stay
compatible with what it added (`docs/release.md`). A major release replaces the list with its own first release.
