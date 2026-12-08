# E-UI15 — The API check of 1.0: a positive and a negative run

Kind: experiment, 2026-12-08. ARCHITECTURE 18 ("The API check of the family"), `docs/compatibility.md`.

Setup: Windows 11, Oracle GraalVM 25.3.4.1 (JDK 25.0.4.1), sbt 2.1.2, Scala 3.9.0, Scala.js 1.23.0, Git Bash;
sbt-mima-plugin 1.2.1, tasty-mima 1.4.1 through `project/TastyMima.scala`. The family's artifacts this build resolves
from the local Ivy repository (84 modules) were copied from `~/.ivy2/local` into the run's scratch Ivy home. The home
directory is written as `${HOME}` below.

## 1. Positive run

Commit `37748ff`, version 1.0.0-SNAPSHOT. There is no tag `v1.0.0`, so the baseline is the commit itself, published
into a scratch Ivy home as 1.0.0: this proves the wiring, not the compatibility of a release.

```
scripts/verify-compatibility.sh
```

Summary (`target/compatibility/compatibility-summary.txt`):

```
# verify-compatibility.sh, 2026-12-08T06:27:26: this checkout 37748ff, version 1.0.0-SNAPSHOT, Scala 3.9.0
# baselines (project/compatibility-baselines.txt): 1.0.0
# scratch Ivy home: ${HOME}/IdeaProjects/scala-ee-ui/target/compatibility/ivy-20261208062724
# the siblings' artifacts copied from ${HOME}/.ivy2: 84 modules
# baseline 1.0.0 built from HEAD = 37748ff (The family's API check: MiMa and TASTy-MiMa from 1.0 on) - no released baseline yet: no tag v1.0.0, and version 1.0.0-SNAPSHOT is not above 1.0.0, so the baseline is this checkout's last commit; that proves the wiring, not the compatibility of a release
# published baseline 1.0.0: 23 JARs
PASS the baseline 1.0.0 is in the scratch repository (23 JARs)
PASS core/mimaReportBinaryIssues
PASS testkit/mimaReportBinaryIssues
PASS forms/mimaReportBinaryIssues
PASS cdi/mimaReportBinaryIssues
PASS rest/mimaReportBinaryIssues
PASS javafx/mimaReportBinaryIssues
PASS javafx-controls/mimaReportBinaryIssues
PASS javafx-richtext/mimaReportBinaryIssues
PASS javafx-terminal/mimaReportBinaryIssues
PASS core/tastyMiMaReportIssues
PASS testkit/tastyMiMaReportIssues
PASS forms/tastyMiMaReportIssues
PASS cdi/tastyMiMaReportIssues
PASS rest/tastyMiMaReportIssues
PASS javafx/tastyMiMaReportIssues
PASS javafx-controls/tastyMiMaReportIssues
PASS javafx-richtext/tastyMiMaReportIssues
PASS javafx-terminal/tastyMiMaReportIssues
PASS coreJS/tastyMiMaReportIssues
PASS testkitJS/tastyMiMaReportIssues
PASS formsJS/tastyMiMaReportIssues
PASS cdiJS/tastyMiMaReportIssues
PASS restJS/tastyMiMaReportIssues
PASS browserJS/tastyMiMaReportIssues
PASS ssrJS/tastyMiMaReportIssues
PASS browser-webauthnJS/tastyMiMaReportIssues
PASS browser-routerJS/tastyMiMaReportIssues
PASS browser-viewportJS/tastyMiMaReportIssues
PASS browser-controlsJS/tastyMiMaReportIssues
PASS browser-formsJS/tastyMiMaReportIssues
PASS browser-testkitJS/tastyMiMaReportIssues
# every check passed
```

TASTy-MiMa names its baseline in the check log for each of the 22 rows, for example
`tastyMiMaReportIssues[browser-formsJS]: TASTy compatible with com.anjunar:scala-ee-ui-browser-forms_sjs1_3:1.0.0`.
MiMa fails a row without a baseline (`mimaFailOnNoPrevious`, its default), so the nine MiMa passes compared too.

The JAR count looks for `*/com.anjunar/scala-ee-ui-*/<version>/jars/*.jar` since this run, so that no directory above
the repository can match it (a hardening taken over from Scala EE Validation's script, where the repository's own
directory had matched; E-V49 there). The count, 23, is the same either way.

## 2. Negative run

An export of `37748ff` (git archive, no worktree) with two public methods removed, one in the core (JVM and Scala.js)
and one in a Scala.js-only module, as if a later release had removed them:

```
core/src/main/scala/com/anjunar/scalaee/ui/i18n/I18n.scala, class MessageCatalog:  def keys: Iterable[MessageKey]
browser/src/main/scala/com/anjunar/scalaee/ui/browser/Request.scala, class RequestContext:  def isDesktop: Boolean
```

Each check ran in that export, in its own sbt invocation, against the baseline of run 1 (the same scratch Ivy home):

```
SBT_OPTS="-Xmx4g -Xss4M -Dsbt.ivy.home=<the scratch Ivy home of run 1>" sbt --server -batch "<check>"
```

All four exit with code 1:

```
[error] scala-ee-ui-core: Failed binary compatibility check against com.anjunar:scala-ee-ui-core_3:1.0.0! Found 1 potential problems
[error]  * method keys()scala.collection.Iterable in class com.anjunar.scalaee.ui.i18n.MessageCatalog does not have a correspondent in current version

[error] tastyMiMaReportIssues[core]: 1 TASTy incompatibilities with com.anjunar:scala-ee-ui-core_3:1.0.0:
[error] * The member com.anjunar.scalaee.ui.i18n.MessageCatalog.keys with signature ():scala.collection.Iterable does not have a correspondant in current version

[error] tastyMiMaReportIssues[coreJS]: 1 TASTy incompatibilities with com.anjunar:scala-ee-ui-core_sjs1_3:1.0.0:
[error] * The member com.anjunar.scalaee.ui.i18n.MessageCatalog.keys with signature ():scala.collection.Iterable does not have a correspondant in current version

[error] tastyMiMaReportIssues[browserJS]: 1 TASTy incompatibilities with com.anjunar:scala-ee-ui-browser_sjs1_3:1.0.0:
[error] * The member com.anjunar.scalaee.ui.browser.RequestContext.isDesktop with signature ():scala.Boolean does not have a correspondant in current version
```

## Findings

* The check is wired for all 22 published library rows: the baseline is built from the commit, published into a
  scratch Ivy home without touching `~/.ivy2/local`, and resolved from there by MiMa and TASTy-MiMa.
* It is not vacuous: a removed public method fails MiMa on the JVM and TASTy-MiMa on the JVM and on Scala.js, also in
  a module that has only a Scala.js row, each naming the member.
* The compatibility of a release is proven only from 1.0.1 on, against the tag `v1.0.0` or the artifacts on Maven
  Central (`--use-published`).
