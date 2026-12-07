package app.pages

import app.AppElement
import app.landing.LandingSources
import app.pages.TableViewPage.{Book, BookQuery}
import com.anjunar.scalaee.property.{Property, computed}
import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.control.data.RemoteListProperty
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView.*
import com.anjunar.scalaee.ui.control.table.TableSelectionMode
import com.anjunar.scalaee.ui.dsl.DslLayer.child
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.{input, inputType}
import com.anjunar.scalaee.ui.forms.InputContainer.inputContainer
import com.anjunar.scalaee.ui.html.Anchor.{anchor, href}
import com.anjunar.scalaee.ui.html.AttributeDsl.{ariaLabel, id, removeAttribute, role, setAttribute, tabIndex}
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.ClassDsl.classes
import com.anjunar.scalaee.ui.html.Dd.dd
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.Dl.dl
import com.anjunar.scalaee.ui.html.Dt.dt
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.Heading.heading
import com.anjunar.scalaee.ui.html.Nav.nav
import com.anjunar.scalaee.ui.html.Paragraph.paragraph
import com.anjunar.scalaee.ui.html.Section.section
import com.anjunar.scalaee.ui.html.Span.span
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.i18n.{RuntimeMessage, i18n}
import com.anjunar.scalaee.ui.router.RouterLink.routerLink
import com.anjunar.scalaee.ui.text.TextValue
import org.scalajs.dom

import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Failure, Success}

/** The product's landing page (UI8, D4): 1.1.7's `npm/scalajs-ui-landing`, which was written against the TypeScript facade
  * that ended with 1.x (2.0, Q-U17), as a page of the site in the browser's DSL. Its sections, designs and both languages
  * stay; what it says is Scala EE UI's: one kernel with the browser and JavaFX where 1.x had Scala and TypeScript.
  *
  * The live example is the starter's `Counter` itself, and the code shown is the starter's text (LandingSources), so a
  * reader copies what this build compiles. The site's header carries the language, design and scheme; the presentation
  * view of 1.1.7's page is not carried over.
  */
object LandingPage {

  private val repo = "https://github.com/anjunar/scala-ee-ui"

  def render(books: RemoteListProperty[Book, BookQuery])(using page: AbstractComponent): Unit = {
    val hydrated = Property(false)
    // On the server nothing changes; in the browser the flag turns once the server's markup is claimed, at once after a
    // navigation on the client.
    if (Rendering.isBrowser) Rendering.afterHydration(hydrated.set(true))

    div {
      classes = Seq("landing")
      hero()
      sameCode()
      liveExample(hydrated)
      capabilities()
      flow()
      forms()
      table(books)
      desktop()
      routing()
      tradeoff()
      comparison()
      getStarted()
      architecture()
      demos()
      origin()
      finalCall()
    }
  }

  // --- Sections ---

  private def hero()(using AbstractComponent): Unit =
    section {
      classes = Seq("hero")
      ariaLabelledBy("hero-title")
      paragraph { classes = Seq("eyebrow"); text(i18n"Scala EE UI 1.0 / One component model, native on every platform") {} }
      heading(1) {
        id = "hero-title"
        text(i18n"One kernel.") {}
        span { text(i18n"Native widgets.") {} }
      }
      div {
        classes = Seq("hero-intro")
        div {
          paragraph {
            classes = Seq("lead")
            text(i18n"A UI framework of the Scala EE family: the same DSL in the browser, on the server and in JavaFX.") {}
          }
          paragraph {
            classes = Seq("hero-detail")
            text(
              i18n"SSR, hydration, routing, typed forms and rich controls, with state on Scala EE Property and services as CDI beans behind a typed REST client."
            ) {}
          }
        }
        div {
          classes = Seq("hero-actions")
          routerLink("/overview") {
            classes = Seq("action", "primary")
            text(i18n"Explore the components") {}
            span { ariaHiddenTrue(); text(" →") {} }
          }
          pageLink("get-started", Seq("action")) { text(i18n"Get started") {} }
          nav {
            classes = Seq("signals")
            ariaLabel = i18n"Technical highlights"
            pageLink("live-title") { text(i18n"SSR + Hydration") {} }
            pageLink("same-code") { text(i18n"Scala EE Property") {} }
            pageLink("forms-title") { text(i18n"Typed forms") {} }
            pageLink("table-title") { text("TableView") {} }
            pageLink("desktop-title") { text("JavaFX") {} }
          }
          div {
            classes = Seq("hero-secondary")
            pageLink("get-started") { text(i18n"Quick Start ↓") {} }
            external(repo, "GitHub ↗")
          }
        }
      }
    }

  private def sameCode()(using AbstractComponent): Unit =
    section {
      classes = Seq("code-section")
      ariaLabelledBy("same-code")
      div {
        classes = Seq("section-heading")
        div {
          heading(2) { id = "same-code"; text(i18n"Same DSL. Native widgets.") {} }
          paragraph { text(i18n"One Property. One event. The browser's DOM and JavaFX's scene graph.") {} }
        }
      }
      div {
        classes = Seq("code-grid")
        noteCard("browser-counter", "Browser · Scala.js", "scala", classOf(LandingSources.counter)) {
          span { text(i18n"Runs below as the live example") {} }
          routerLink("/state") { text(i18n"Explore reactive state ↗") {} }
        }
        noteCard("javafx-counter", "JavaFX · JVM", "scala", classOf(LandingSources.javafxCounter)) {
          span { text(i18n"Modena's own Label and Button") {} }
          external(s"$repo/tree/master/javafx-controls", i18n"The JavaFX controls ↗")
        }
      }
    }

  private def liveExample(hydrated: Property[Boolean])(using AbstractComponent): Unit =
    section {
      classes = Seq("section", "section-live")
      ariaLabelledBy("live-title")
      heading(2) { id = "live-title"; text(i18n"From server HTML to interaction") {} }
      div {
        classes = Seq("proof")
        id = "live-proof"
        setAttribute("data-state", computed(if (hydrated()) "hydrated" else "ssr"))
        div {
          classes = Seq("proof-heading")
          div {
            span { classes = Seq("proof-label"); text(i18n"Actual Scala EE UI output") {} }
            span { classes = Seq("proof-title"); text(i18n"Counter / the starter's component tree") {} }
          }
          span {
            classes = Seq("proof-status")
            text(computed(if (hydrated()) i18n"Hydrated" else i18n"SSR ready")) {}
          }
        }
        div {
          id = "counter-root"
          child(new example.Counter) {}
        }
        paragraph {
          id = "runtime-status"
          role = "status"
          text(
            computed(
              if (hydrated()) i18n"Hydrated: the tree the server rendered now reacts to Increment."
              else i18n"Server-rendered HTML. Once the page is hydrated, the same tree reacts to Increment."
            )
          ) {}
        }
      }
    }

  private def capabilities()(using AbstractComponent): Unit = {
    val items = Seq(
      (
        "server-rendering",
        i18n"Server rendering and hydration",
        i18n"Render HTML on the server, then hydrate the same component tree in the browser without building it again."
      ),
      (
        "reactive-state",
        i18n"State on Scala EE Property",
        i18n"Read, set and derive holders. A change runs one listener and one native setter: no virtual tree, no re-render."
      ),
      (
        "one-kernel",
        i18n"One kernel, native widgets",
        i18n"The tree, its lifecycle, ownership and control flow are common. The browser keeps the DOM, JavaFX keeps its nodes."
      ),
      (
        "typed-forms",
        i18n"Forms on Scala EE Validation",
        i18n"Fields typed by the model, converters and constraints, validated live in the page's language and with the server's violations."
      ),
      (
        "family",
        i18n"CDI and REST from the family",
        i18n"Services are beans. The typed JAX-RS client calls the same interface on the server and in the browser."
      ),
      (
        "source-first-i18n",
        i18n"Source-first i18n",
        i18n"Messages stay in the code, catalogs hold the translations, and the URL carries the language."
      )
    )
    section {
      classes = Seq("section")
      ariaLabelledBy("capabilities-title")
      paragraph { classes = Seq("eyebrow"); text(i18n"The essentials") {} }
      heading(2) { id = "capabilities-title"; text(i18n"What you get") {} }
      div {
        classes = Seq("capabilities")
        items.zipWithIndex.foreach { case ((anchorId, title, body), index) =>
          el("article") {
            id = anchorId
            span { classes = Seq("number"); text(f"${index + 1}%02d") {} }
            heading(3) { text(title) {} }
            paragraph { text(body) {} }
          }
        }
      }
    }
  }

  private def flow()(using AbstractComponent): Unit =
    section {
      classes = Seq("section", "section-showcase")
      ariaLabelledBy("showcase-title")
      id = "showcase"
      heading(2) { id = "showcase-title"; text(i18n"Application building blocks") {} }
      el("article") {
        classes = Seq("showcase")
        div {
          classes = Seq("preview", "flow-preview")
          flowStep("01", i18n"Server HTML · readable UI")
          flowStep("02", i18n"Hydration · claim the existing tree")
          flowStep("03", i18n"Interactive application · state + events")
        }
        div {
          classes = Seq("showcase-body")
          heading(3) { text(i18n"HTML first. Interaction follows.") {} }
          paragraph {
            text(
              i18n"SSR produces the page. Hydration attaches behaviour to the same component tree, node by node. Try the counter above to see that handoff."
            ) {}
          }
          routerLink("/rendering") { text(i18n"Explore rendering and lifecycle ↗") {} }
        }
      }
    }

  private def forms()(using AbstractComponent): Unit = {
    val profile = DemoProfile()
    profile.name.set("Mira")
    profile.email.set("mira@example.com")

    section {
      classes = Seq("section", "section-showcase")
      ariaLabelledBy("forms-title")
      heading(2) { id = "forms-title"; text(i18n"Forms that connect to your model") {} }
      el("article") {
        classes = Seq("showcase")
        div {
          classes = Seq("preview")
          form(profile) {
            inputContainer(i18n"Name") { input(_.name) {} }
            inputContainer(i18n"Email address") { input(_.email) { inputType = "email" } }
          }
          paragraph {
            classes = Seq("preview-caption")
            text(computed(s"name = ${profile.name()} · email = ${profile.email()}")) {}
          }
        }
        div {
          classes = Seq("showcase-body")
          paragraph {
            text(
              i18n"A field is named by the model, so a misspelt one does not compile. Its constraints come from Scala EE Validation: empty the name or break the address to see them checked as you type."
            ) {}
          }
          routerLink("/forms") { text(i18n"Try the form ↗") {} }
        }
      }
    }
  }

  private def table(books: RemoteListProperty[Book, BookQuery])(using AbstractComponent): Unit =
    section {
      classes = Seq("section", "section-showcase")
      ariaLabelledBy("table-title")
      heading(2) { id = "table-title"; text(i18n"Data views with room to grow") {} }
      el("article") {
        classes = Seq("showcase")
        div {
          classes = Seq("preview", "table-showcase")
          div {
            classes = Seq("table-highlights")
            ariaLabel = i18n"TableView highlights"
            highlight(i18n"1,000 rows", i18n"Virtualized remote ranges")
            highlight(i18n"Sortable columns", i18n"Resize, reorder and show or hide")
            highlight(i18n"Multiple selection", i18n"Pointer and keyboard focus")
          }
          div {
            classes = Seq("table-window")
            tabIndex = 0
            role = "region"
            ariaLabel = i18n"Interactive book table"
            div {
              classes = Seq("table-preview-size")
              tableView[Book](books) {
                rowKey = _.title
                rowHeight = 40.0
                tableMenuButtonVisible = true
                columnMenuText = "Columns"
                selectionMode = TableSelectionMode.Multiple

                column[Book, String]("Title") {
                  prefWidth = 260.0
                  minWidth = 140.0
                  maxWidth = 900.0
                  sortable = true
                  sortKey = "title"
                  cell(book => text(book.title) {})
                }
                column[Book, String]("Author") {
                  prefWidth = 190.0
                  minWidth = 100.0
                  maxWidth = 600.0
                  sortable = true
                  sortKey = "author"
                  cell(book => text(book.author) {})
                }
                column[Book, Int]("Year") {
                  prefWidth = 90.0
                  minWidth = 70.0
                  maxWidth = 300.0
                  sortable = true
                  sortKey = "year"
                  cell(book => text(book.year.toString) {})
                }

                header {
                  div { classes = Seq("table-preview-header"); text(i18n"Remote catalogue · visible rows load on demand") {} }
                }
                placeholder {
                  div { classes = Seq("ui-table-default-placeholder"); text(i18n"No books found.") {} }
                }
              }
            }
          }
        }
        div {
          classes = Seq("showcase-body")
          paragraph {
            text(
              i18n"Sort a header, select several rows, resize or reorder columns and scroll through remote ranges. This TableView reads the same remote list as the full page."
            ) {}
          }
          routerLink("/table") { text(i18n"Explore every TableView feature ↗") {} }
        }
      }
    }

  private def desktop()(using AbstractComponent): Unit =
    section {
      classes = Seq("section", "section-showcase")
      ariaLabelledBy("desktop-title")
      heading(2) { id = "desktop-title"; text(i18n"The same DSL on the desktop") {} }
      el("article") {
        classes = Seq("showcase")
        div {
          classes = Seq("preview", "flow-preview")
          flowStep("01", i18n"Modena's controls · native look and keyboard")
          flowStep("02", i18n"JavaFX layouts and CSS · spacing, padding, style classes")
          flowStep("03", i18n"Cells, windows and popovers · on the same kernel")
        }
        div {
          classes = Seq("showcase-body")
          paragraph {
            text(
              i18n"scala-ee-ui-javafx is scala-jfx on the common kernel. Its controls are JavaFX's own, and its setters take Property holders directly. JCommander, a JavaFX application, runs on it and builds as a native image."
            ) {}
          }
          external(s"$repo/tree/master/javafx", i18n"Read the JavaFX module ↗")
        }
      }
    }

  private def routing()(using AbstractComponent): Unit =
    section {
      classes = Seq("section", "section-routing")
      ariaLabelledBy("routing-title")
      heading(2) { id = "routing-title"; text(i18n"Routes are application structure") {} }
      el("article") {
        classes = Seq("routing-strip")
        div {
          paragraph {
            text(
              i18n"Declarative routes, nested outlets and constrained parameters, with the server's response status set by the router."
            ) {}
          }
        }
        div {
          classes = Seq("route-preview")
          ariaLabel = i18n"Example route hierarchy"
          span { text("/router") {} }
          span { text("/user") {} }
          span { text("/42") {} }
        }
        routerLink("/router/user/42") { text(i18n"Follow the route ↗") {} }
      }
      paragraph {
        classes = Seq("tradeoff-note")
        text(
          i18n"Readable without JavaScript: server content, route links and configured collection pagers. Editing, client validation, virtualization and richer navigation need JavaScript; server-side writes still belong to your application."
        ) {}
      }
    }

  private def tradeoff()(using AbstractComponent): Unit =
    section {
      classes = Seq("section", "section-tradeoff")
      id = "why-ui"
      ariaLabelledBy("why-title")
      paragraph { classes = Seq("eyebrow"); text(i18n"Architectural choices") {} }
      heading(2) { id = "why-title"; text(i18n"A different trade-off") {} }
      paragraph {
        classes = Seq("comparison-intro")
        text(
          i18n"The interesting question is which architecture fits your application. Scala EE UI brings one kernel, explicit Properties and application components to the browser and the desktop."
        ) {}
      }
      paragraph {
        classes = Seq("tradeoff-note")
        text(
          i18n"These are architecture choices, not a feature ranking. The linked official documentation describes each alternative. Evaluate Scala EE UI's coverage and ecosystem against your project's needs: it is an option for developers who prefer an explicit, typed, application-oriented framework in Scala."
        ) {}
      }
    }

  private def comparison()(using AbstractComponent): Unit = {
    val rows = Seq(
      (
        "Laminar",
        "https://laminar.dev/documentation",
        i18n"Scala.js UI composition with Airstream observables.",
        i18n"Consider Scala EE UI for an integrated stack of SSR, forms and controls, and for the same DSL on JavaFX."
      ),
      (
        "ScalaFX",
        "https://www.scalafx.org/",
        i18n"A Scala DSL over JavaFX's API and its properties.",
        i18n"Consider Scala EE UI for one DSL and one state model that the browser and JavaFX share."
      ),
      (
        "React",
        "https://react.dev/learn/creating-a-react-app",
        i18n"JavaScript components, commonly with JSX and TypeScript. Recommended frameworks provide application infrastructure.",
        i18n"Consider Scala EE UI for a Scala implementation, synchronous Properties and controls that share the kernel's lifecycle."
      ),
      (
        "Vue",
        "https://vuejs.org/guide/introduction.html",
        i18n"A reactive JavaScript/TypeScript framework with templates, and optional render functions or JSX.",
        i18n"Consider Scala EE UI for a typed composition DSL whose view models are shared with the server and the desktop."
      )
    )
    section {
      classes = Seq("section", "section-comparison")
      ariaLabelledBy("comparison-title")
      heading(2) { id = "comparison-title"; text(i18n"Compare the approaches") {} }
      div {
        classes = Seq("table-scroll")
        tabIndex = 0
        role = "region"
        ariaLabel = i18n"Framework comparison"
        el("table") {
          classes = Seq("comparison")
          el("caption") {
            classes = Seq("sr-only")
            text(i18n"Authoring models and reasons to consider Scala EE UI alongside four established alternatives") {}
          }
          el("thead") {
            el("tr") {
              columnHeader(i18n"Tool")
              columnHeader(i18n"Its approach")
              columnHeader(i18n"Where Scala EE UI takes another path")
            }
          }
          el("tbody") {
            el("tr") {
              classes = Seq("ui-row")
              el("th") { setAttribute("scope", "row"); text("Scala EE UI") {} }
              el("td") { text(i18n"Scala DSL over one kernel, with backends for the DOM, the server's HTML and JavaFX.") {} }
              el("td") { text(i18n"Properties, SSR, hydration, forms, CDI and REST from the Scala EE family.") {} }
            }
            rows.foreach { case (name, link, approach, path) =>
              el("tr") {
                el("th") { setAttribute("scope", "row"); external(link, s"$name ↗") }
                el("td") { text(approach) {} }
                el("td") { text(path) {} }
              }
            }
          }
        }
      }
    }
  }

  private def getStarted()(using AbstractComponent): Unit = {
    val release = LandingSources.release

    startSection("get-started", "start-title", i18n"Get started") {
      starter(i18n"Browser") {
        paragraph {
          text(i18n"For a Scala.js project on sbt 2. You need a JDK and sbt; serving the page locally also uses Node.js.") {}
        }
        codeCard("browser-install", "build.sbt", "scala", s"""libraryDependencies +=\n  "com.anjunar" %% "scala-ee-ui-browser" % "$release"\n""")
      }
      starter(i18n"JavaFX") {
        paragraph {
          text(i18n"For a JVM project on sbt 2 with JavaFX 25. OpenJFX comes from Maven Central for your platform.") {}
        }
        codeCard(
          "javafx-install",
          "build.sbt",
          "scala",
          s"""libraryDependencies +=\n  "com.anjunar" %% "scala-ee-ui-javafx-controls" % "$release"\n"""
        )
      }
    }

    startSection("mount", "mount-title", i18n"Mount your component") {
      starter(i18n"Browser") {
        codeCard("browser-main", "src/main/scala/example/Main.scala", "scala", LandingSources.main)
      }
      starter(i18n"JavaFX") {
        codeCard("javafx-main", "src/main/scala/example/Main.scala", "scala", LandingSources.javafxMain)
      }
    }

    startSection("starter-files", "starter-files-title", i18n"Complete starter files") {
      starter(i18n"Browser") {
        el("details") {
          el("summary") { text(i18n"New project? Copy the complete starter") {} }
          paragraph {
            classes = Seq("muted")
            text(i18n"Create these files in an empty folder. The minimal counter uses the browser's own styling.") {}
          }
          codeCard("starter-build", "build.sbt", "scala", LandingSources.buildSbt)
          codeCard("starter-plugins", "project/plugins.sbt", "scala", LandingSources.pluginsSbt)
          codeCard("starter-properties", "project/build.properties", "properties", LandingSources.buildProperties)
          codeCard("starter-counter", "src/main/scala/example/Counter.scala", "scala", LandingSources.counter)
          codeCard("starter-main", "src/main/scala/example/Main.scala", "scala", LandingSources.main)
          codeCard("starter-host", "index.html", "html", LandingSources.indexHtml)
        }
      }
      starter(i18n"JavaFX") {
        paragraph {
          text(
            i18n"The counter at the top of this page is the JavaFX view; Main above launches it. The guide shows a complete JavaFX build."
          ) {}
        }
        external(s"$repo/tree/master/docs/guide", i18n"Read the guide ↗")
      }
    }

    startSection("run", "run-title", i18n"Run your application") {
      starter(i18n"Browser") {
        paragraph { classes = Seq("step"); text(i18n"BUILD & SERVE") {} }
        codeCard("browser-run", "Terminal · Shell", "bash", "sbt --server fastLinkJS\nnpx --yes http-server . -p 8080\n")
        paragraph {
          text(i18n"Open http://localhost:8080. Download the starter's files:") {}
        }
        el("ul") {
          classes = Seq("downloads")
          Seq("build.sbt", "plugins.sbt", "build.properties", "Counter.scala", "Main.scala", "index.html").foreach { file =>
            el("li") {
              anchor(file) {
                href = s"starters/$file"
                setAttribute("download", file)
              }
            }
          }
        }
      }
      starter(i18n"JavaFX") {
        paragraph { classes = Seq("step"); text(i18n"RUN") {} }
        codeCard("javafx-run", "Terminal · Shell", "bash", "sbt --server run\n")
        paragraph { text(i18n"A window opens with the counter. Its look is Modena's, JavaFX's own.") {} }
      }
    }
  }

  private def architecture()(using AbstractComponent): Unit =
    section {
      classes = Seq("section", "section-architecture", "architecture")
      ariaLabelledBy("architecture-title")
      div {
        paragraph { classes = Seq("eyebrow"); text(i18n"Under the DSL") {} }
        heading(2) {
          id = "architecture-title"
          text(i18n"One kernel.") {}
          span { text(i18n"Native platforms.") {} }
        }
        paragraph {
          text(
            i18n"The kernel keeps the logical tree, its lifecycle, ownership and control flow, and runs on the JVM, Node.js and Scala Native. Each platform keeps its widgets, layout, styling and events: there is no common Button."
          ) {}
        }
        paragraph {
          text(i18n"Android and iOS are experimental and follow after 1.0, each after a proof of concept.") {}
        }
        external(s"$repo/blob/master/docs/ARCHITECTURE.md", i18n"Read the architecture ↗")
      }
      div {
        classes = Seq("architecture-map")
        role = "img"
        ariaLabel =
          i18n"The browser, the server and JavaFX each render through their own backend onto one kernel, which keeps the tree, its lifecycle and ownership; Scala EE Property, Validation, CDI and JAX-RS lie beneath it."
        div {
          classes = Seq("platform-trio")
          platform(i18n"Browser", i18n"DOM and hydration")
          platform(i18n"Server", i18n"HTML for SSR")
          platform("JavaFX", i18n"Scene graph")
        }
        div { classes = Seq("connector"); ariaHiddenTrue() }
        div {
          classes = Seq("runtime-box")
          el("strong") { text(i18n"scala-ee-ui-core · one kernel") {} }
          span { text(i18n"Tree / Lifecycle / Ownership / Control flow") {} }
        }
        div { classes = Seq("runtime-target"); text("Scala EE Property · Validation · CDI · JAX-RS") {} }
      }
    }

  private def demos()(using AbstractComponent): Unit =
    section {
      classes = Seq("section", "section-demos")
      id = "demos"
      ariaLabelledBy("demos-title")
      paragraph { classes = Seq("eyebrow"); text(i18n"Explore the project") {} }
      heading(2) { id = "demos-title"; text(i18n"Go beyond the first example") {} }
      div {
        classes = Seq("two-col")
        routerLink("/overview") {
          classes = Seq("demo-link")
          heading(3) { text(i18n"Component showcase") {} }
          paragraph {
            text(i18n"Every part of the browser module, live: layout, windows, router, i18n, forms, tables and more.") {}
          }
          span { text(i18n"Explore the components →") {} }
        }
        anchor() {
          href = s"$repo/tree/master/sample"
          classes = Seq("demo-link")
          heading(3) { text(i18n"Sample application") {} }
          paragraph {
            text(
              i18n"A task board with one shared view model: rendered on the server, hydrated, and calling its service through the JAX-RS client."
            ) {}
          }
          span { text(i18n"Read the sample ↗") {} }
        }
      }
      dl {
        classes = Seq("metadata")
        meta(i18n"Current version") { text(LandingSources.release) {} }
        meta(i18n"License") { external(s"$repo/blob/master/LICENSE", "MIT ↗") }
        meta(i18n"Scala / Scala.js") { text(s"${LandingSources.scalaVersion} / ${LandingSources.scalaJsVersion}") {} }
        meta(i18n"Platforms") { text(i18n"Browser, server, JavaFX") {} }
        meta(i18n"Android and iOS") { text(i18n"Experimental, after 1.0") {} }
        meta(i18n"Source & issues") { external(repo, "GitHub ↗") }
      }
    }

  private def origin()(using AbstractComponent): Unit =
    section {
      classes = Seq("section", "section-origin", "origin")
      ariaLabelledBy("origin-title")
      div {
        paragraph { classes = Seq("eyebrow"); text(i18n"The reasoning behind it") {} }
        heading(2) { id = "origin-title"; text(i18n"Why Scala EE UI exists") {} }
      }
      div {
        paragraph {
          text(
            i18n"scalajs-ui and scala-jfx had one design and two kernels: the second was a port of the first, on another state system. Scala EE UI keeps one kernel and lets each platform keep what makes it native."
          ) {}
        }
        paragraph {
          text(
            i18n"It is a member of the Scala EE family: state is Scala EE Property, forms validate with Scala EE Validation, services are CDI beans and reach the server through the JAX-RS client. Explicit state, owned lifecycles and useful server HTML guide the design."
          ) {}
        }
      }
    }

  private def finalCall()(using AbstractComponent): Unit =
    section {
      classes = Seq("final-cta")
      ariaLabelledBy("explore-title")
      heading(2) { id = "explore-title"; text(i18n"Explore Scala EE UI") {} }
      paragraph { text(i18n"One kernel. Choose the platform that fits your application.") {} }
      div {
        classes = Seq("actions")
        routerLink("/overview") { classes = Seq("action", "primary"); text(i18n"Component showcase") {} }
        pageLink("get-started", Seq("action")) { text(i18n"Get started") {} }
        external(repo, "GitHub ↗", Seq("text-action"))
        external(s"$repo/tree/master/docs/guide", i18n"Documentation ↗", Seq("text-action"))
        pageLink("hero-title", Seq("text-action")) { text(i18n"Back to top ↑") {} }
      }
    }

  // --- Parts ---

  /** A code file as the page shows it: its name, a copy button once the page runs, its highlighted text and a note. */
  private def codeCard(anchorId: String, label: String, language: String, source: String)(using AbstractComponent): Unit =
    card(anchorId, label, language, source, None)

  /** A code file with a note under it. */
  private def noteCard(anchorId: String, label: String, language: String, source: String)(note: AbstractComponent ?=> Unit)(using
      AbstractComponent
  ): Unit =
    card(anchorId, label, language, source, Some[AbstractComponent ?=> Unit](note))

  private def card(anchorId: String, label: String, language: String, source: String, note: Option[AbstractComponent ?=> Unit])(using
      AbstractComponent
  ): Unit = {
    val copied = Property(0)
    el("article") {
      classes = Seq("code-card")
      setAttribute("data-language", language)
      el("header") {
        el("strong") { classes = Seq("code-label"); text(label) {} }
        button(computed(copied() match {
          case 1 => i18n"Copied"
          case 2 => i18n"Copy failed"
          case _ => i18n"Copy"
        })) {
          classes = Seq("code-copy")
          setAttribute("data-state", computed(if (copied() == 1) "copied" else "idle"))
          ariaLabel = s"Copy $label"
          // Without the runtime the button does nothing, so it is shown only where it works.
          setAttribute("hidden", "")
          val self = summon[com.anjunar.scalaee.ui.html.Button]
          if (Rendering.isBrowser) Rendering.afterHydration(self.removeAttribute("hidden"))
          onClick { _ =>
            try
              dom.window.navigator.clipboard.writeText(source).toFuture.onComplete {
                case Success(_) => copied.set(1)
                case Failure(_) => copied.set(2)
              }
            catch { case _: Throwable => copied.set(2) }
          }
        }
      }
      el("pre") {
        tabIndex = 0
        ariaLabel = s"$label code"
        el("code") {
          id = anchorId
          classes = Seq(s"language-$language")
          highlighted(source.stripSuffix("\n"))
        }
      }
      note.foreach(body => div { classes = Seq("code-note"); body })
    }
  }

  /** 1.1.7's highlighting, done while the page renders: keywords, strings, numbers, types and comments in spans, so that
    * it shows without JavaScript and copying takes the text as it is.
    */
  private def highlighted(source: String)(using AbstractComponent): Unit = {
    val token =
      """("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|//[^\n]*|\b(?:import|package|final|class|object|val|def|extends|override|new|true|false|enablePlugins)\b|\b\d+(?:\.\d+)*\b|\b[A-Z][A-Za-z0-9_]*\b)""".r
    var at = 0
    token.findAllMatchIn(source).foreach { found =>
      if (found.start > at) text(source.substring(at, found.start)) {}
      val part = found.matched
      val kind =
        if (part.startsWith("//")) "comment"
        else if (part.startsWith("\"") || part.startsWith("'")) "string"
        else if (part.head.isDigit) "number"
        else if (part.head.isUpper) "type"
        else "keyword"
      span { classes = Seq(s"token-$kind"); text(part) {} }
      at = found.end
    }
    if (at < source.length) text(source.substring(at)) {}
  }

  /** The class of a source file, without its package and imports. */
  private def classOf(source: String): String =
    source.substring(source.indexOf("final class"))

  private def startSection(sectionId: String, titleId: String, title: RuntimeMessage)(body: AbstractComponent ?=> Unit)(using
      AbstractComponent
  ): Unit =
    section {
      classes = Seq("section", "section-start")
      id = sectionId
      ariaLabelledBy(titleId)
      heading(2) { id = titleId; text(title) {} }
      div { classes = Seq("two-col"); body }
    }

  private def starter(title: RuntimeMessage)(body: AbstractComponent ?=> Unit)(using AbstractComponent): Unit =
    el("article") {
      classes = Seq("starter")
      heading(3) { text(title) {} }
      body
    }

  private def flowStep(number: String, label: RuntimeMessage)(using AbstractComponent): Unit =
    div {
      classes = Seq("flow-step")
      el("b") { text(number) {} }
      span { text(label) {} }
    }

  private def highlight(title: RuntimeMessage, body: RuntimeMessage)(using AbstractComponent): Unit =
    div {
      el("strong") { text(title) {} }
      span { text(body) {} }
    }

  private def platform[T](name: T, detail: RuntimeMessage)(using AbstractComponent, TextValue[T]): Unit =
    div {
      el("strong") { text(name) {} }
      el("small") { text(detail) {} }
    }

  private def meta(term: RuntimeMessage)(value: AbstractComponent ?=> Unit)(using AbstractComponent): Unit =
    div {
      dt { text(term) {} }
      dd { value }
    }

  private def columnHeader(label: RuntimeMessage)(using AbstractComponent): Unit =
    el("th") { setAttribute("scope", "col"); text(label) {} }

  /** A link to a section of this page. Through the router it scrolls and keeps the page (Router.applyState); its href is
    * the page's own address in the page's language, so that it also works without JavaScript.
    */
  private def pageLink(target: String, linkClasses: Seq[String] = Nil)(body: AbstractComponent ?=> Unit)(using
      AbstractComponent
  ): Unit =
    routerLink(s"/#$target", activeClass = "is-current-page") {
      if (linkClasses.nonEmpty) classes = linkClasses
      body
    }

  private def external[T](url: String, label: T, linkClasses: Seq[String] = Nil)(using AbstractComponent, TextValue[T]): Unit =
    anchor(label) {
      href = url
      if (linkClasses.nonEmpty) classes = linkClasses
    }

  private def el(tag: String)(body: AppElement ?=> Unit)(using AbstractComponent): AppElement =
    AppElement.element(tag)(body)

  private def ariaLabelledBy(target: String)(using com.anjunar.scalaee.ui.html.AttributeDsl): Unit =
    setAttribute("aria-labelledby", target)

  private def ariaHiddenTrue()(using com.anjunar.scalaee.ui.html.AttributeDsl): Unit =
    setAttribute("aria-hidden", "true")
}
