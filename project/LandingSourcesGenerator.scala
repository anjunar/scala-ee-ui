import sbt._

/** Generates `app.landing.LandingSources` for the site's landing page (UI8, D4): the text of the starter project in
  * `site/starter` and of the JavaFX snippet in `site/snippets/javafx`, and the versions the page names.
  *
  * The page shows these files and offers them for download (site/vite.config.js serves them under `starters/`); the
  * starter's `Counter` is compiled into the site as its live example, the starter by `siteStarter` and the snippet by
  * `siteSnippets`. So what a reader copies is what this build compiles, and a starter that names another version of
  * Scala, Scala.js or sbt than the build, or another release than the last one (on a release's commit: the release
  * itself), fails the site's compile here.
  */
object LandingSourcesGenerator {

  final case class Versions(release: String, scala: String, scalaJs: String, sbt: String)

  def apply(starterDir: File, snippetDir: File, versions: Versions, sourceManagedDir: File): Seq[File] = {
    val buildSbt        = read(starterDir / "build.sbt")
    val pluginsSbt      = read(starterDir / "project" / "plugins.sbt")
    val buildProperties = read(starterDir / "project" / "build.properties")

    check("site/starter/build.sbt: scalaVersion", """scalaVersion\s*:=\s*"([^"]+)"""", buildSbt, versions.scala)
    check("site/starter/build.sbt: scala-ee-ui-browser", """"scala-ee-ui-browser"\s*%\s*"([^"]+)"""", buildSbt, versions.release)
    check("site/starter/project/plugins.sbt: sbt-scalajs", """"sbt-scalajs"\s*%\s*"([^"]+)"""", pluginsSbt, versions.scalaJs)
    check("site/starter/project/build.properties: sbt.version", """sbt\.version\s*=\s*(\S+)""", buildProperties, versions.sbt)

    val strings = Seq(
      "release"         -> versions.release,
      "scalaVersion"    -> versions.scala,
      "scalaJsVersion"  -> versions.scalaJs,
      "sbtVersion"      -> versions.sbt,
      "buildSbt"        -> buildSbt,
      "pluginsSbt"      -> pluginsSbt,
      "buildProperties" -> buildProperties,
      "counter"         -> read(starterDir / "src" / "main" / "scala" / "example" / "Counter.scala"),
      "main"            -> read(starterDir / "src" / "main" / "scala" / "example" / "Main.scala"),
      "indexHtml"       -> read(starterDir / "index.html"),
      "javafxCounter"   -> read(snippetDir / "src" / "main" / "scala" / "example" / "Counter.scala"),
      "javafxMain"      -> read(snippetDir / "src" / "main" / "scala" / "example" / "Main.scala")
    )

    val target  = sourceManagedDir / "app" / "landing" / "LandingSources.scala"
    val members = strings.map { case (name, value) => s"""  val $name: String = "${escape(value)}"""" }
    val content =
      s"""package app.landing
         |
         |// Generated from site/starter and site/snippets by project/LandingSourcesGenerator.scala; do not edit.
         |object LandingSources {
         |${members.mkString("\n\n")}
         |}
         |""".stripMargin

    if (!target.exists() || IO.read(target) != content) IO.write(target, content)
    Seq(target)
  }

  /** The text as a reader sees it: line feeds only, ending in one. */
  private def read(file: File): String =
    IO.read(file).replace("\r\n", "\n").stripSuffix("\n") + "\n"

  private def check(what: String, pattern: String, text: String, expected: String): Unit = {
    val found = pattern.r.findFirstMatchIn(text).map(_.group(1))
    if (!found.contains(expected))
      sys.error(s"$what is ${found.getOrElse("missing")}, the build expects $expected: the starter must name a release and the build's tools")
  }

  private def escape(value: String): String =
    value.flatMap {
      case '\\' => "\\\\"
      case '"'  => "\\\""
      case '\n' => "\\n"
      case '\t' => "\\t"
      case c    => c.toString
    }
}
