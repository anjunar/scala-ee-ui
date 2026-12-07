package app.i18n

import app.i18n.TranslationSupport.de
import com.anjunar.scalaee.ui.i18n.{CatalogEntry, i18n}

/** The landing page in German (UI8, D4). Where its English is 1.1.7's, the German is 1.1.7's too (messages.de.json of
  * npm/scalajs-ui-landing); the rest is new. "Name" and "Email address" are the forms page's.
  */
object LandingPageTranslations {

  val entries: Seq[CatalogEntry] = Seq(
    de(
      i18n"Scala EE UI 1.0 / One component model, native on every platform",
      "Scala EE UI 1.0 / Ein Komponentenmodell, auf jeder Plattform nativ"
    ),
    de(i18n"One kernel.", "Ein Kern."),
    de(i18n"Native widgets.", "Native Widgets."),
    de(
      i18n"A UI framework of the Scala EE family: the same DSL in the browser, on the server and in JavaFX.",
      "Ein UI-Framework der Scala-EE-Familie: dieselbe DSL im Browser, auf dem Server und in JavaFX."
    ),
    de(
      i18n"SSR, hydration, routing, typed forms and rich controls, with state on Scala EE Property and services as CDI beans behind a typed REST client.",
      "SSR, Hydration, Routing, typisierte Formulare und umfangreiche Steuerelemente, mit Zustand auf Scala EE Property und Diensten als CDI-Beans hinter einem typisierten REST-Client."
    ),
    de(i18n"Explore the components", "Komponenten entdecken"),
    de(i18n"Get started", "Loslegen"),
    de(i18n"Technical highlights", "Technische Schwerpunkte"),
    de(i18n"SSR + Hydration", "SSR + Hydration"),
    de(i18n"Scala EE Property", "Scala EE Property"),
    de(i18n"Typed forms", "Typisierte Formulare"),
    de(i18n"Quick Start ↓", "Schnellstart ↓"),
    de(i18n"Same DSL. Native widgets.", "Dieselbe DSL. Native Widgets."),
    de(
      i18n"One Property. One event. The browser's DOM and JavaFX's scene graph.",
      "Eine Property. Ein Ereignis. Das DOM des Browsers und der Szenengraph von JavaFX."
    ),
    de(i18n"Runs below as the live example", "Läuft unten als Live-Beispiel"),
    de(i18n"Explore reactive state ↗", "Reaktiven Zustand ausprobieren ↗"),
    de(i18n"Modena's own Label and Button", "Label und Button von Modena selbst"),
    de(i18n"The JavaFX controls ↗", "Die JavaFX-Steuerelemente ↗"),
    de(i18n"From server HTML to interaction", "Vom Server-HTML zur Interaktion"),
    de(i18n"Actual Scala EE UI output", "Echte Scala-EE-UI-Ausgabe"),
    de(i18n"Counter / the starter's component tree", "Zähler / der Komponentenbaum des Starters"),
    de(i18n"Hydrated", "Hydriert"),
    de(i18n"SSR ready", "SSR bereit"),
    de(
      i18n"Hydrated: the tree the server rendered now reacts to Increment.",
      "Hydriert: Der Baum, den der Server gerendert hat, reagiert jetzt auf Increment."
    ),
    de(
      i18n"Server-rendered HTML. Once the page is hydrated, the same tree reacts to Increment.",
      "Auf dem Server erzeugtes HTML. Sobald die Seite hydriert ist, reagiert derselbe Baum auf Increment."
    ),
    de(i18n"Server rendering and hydration", "Server-Rendering und Hydration"),
    de(
      i18n"Render HTML on the server, then hydrate the same component tree in the browser without building it again.",
      "Erzeuge HTML auf dem Server und hydriere denselben Komponentenbaum anschließend im Browser, ohne ihn neu aufzubauen."
    ),
    de(i18n"State on Scala EE Property", "Zustand auf Scala EE Property"),
    de(
      i18n"Read, set and derive holders. A change runs one listener and one native setter: no virtual tree, no re-render.",
      "Holder lesen, setzen und ableiten. Eine Änderung ruft einen Listener und einen nativen Setter auf: kein virtueller Baum, kein erneutes Rendern."
    ),
    de(i18n"One kernel, native widgets", "Ein Kern, native Widgets"),
    de(
      i18n"The tree, its lifecycle, ownership and control flow are common. The browser keeps the DOM, JavaFX keeps its nodes.",
      "Baum, Lebenszyklus, Besitz und Kontrollfluss sind gemeinsam. Der Browser behält das DOM, JavaFX behält seine Knoten."
    ),
    de(i18n"Forms on Scala EE Validation", "Formulare auf Scala EE Validation"),
    de(
      i18n"Fields typed by the model, converters and constraints, validated live in the page's language and with the server's violations.",
      "Felder, die das Modell typisiert, Konverter und Constraints, live geprüft in der Sprache der Seite und mit den Verletzungen des Servers."
    ),
    de(i18n"CDI and REST from the family", "CDI und REST aus der Familie"),
    de(
      i18n"Services are beans. The typed JAX-RS client calls the same interface on the server and in the browser.",
      "Dienste sind Beans. Der typisierte JAX-RS-Client ruft dieselbe Schnittstelle auf dem Server und im Browser auf."
    ),
    de(i18n"Source-first i18n", "Internationalisierung am Quelltext"),
    de(
      i18n"Messages stay in the code, catalogs hold the translations, and the URL carries the language.",
      "Texte bleiben im Code, Kataloge enthalten die Übersetzungen, und die URL trägt die Sprache."
    ),
    de(i18n"The essentials", "Die Grundlagen"),
    de(i18n"What you get", "Was Scala EE UI mitbringt"),
    de(i18n"Application building blocks", "Bausteine für Anwendungen"),
    de(i18n"Server HTML · readable UI", "Server-HTML · lesbare Oberfläche"),
    de(i18n"Hydration · claim the existing tree", "Hydration · vorhandenen Baum übernehmen"),
    de(i18n"Interactive application · state + events", "Interaktive Anwendung · Zustand + Ereignisse"),
    de(i18n"HTML first. Interaction follows.", "Zuerst HTML. Dann Interaktion."),
    de(
      i18n"SSR produces the page. Hydration attaches behaviour to the same component tree, node by node. Try the counter above to see that handoff.",
      "SSR erzeugt die Seite. Hydration ergänzt das Verhalten am selben Komponentenbaum, Knoten für Knoten. Am Zähler oben kannst du diesen Übergang ausprobieren."
    ),
    de(i18n"Explore rendering and lifecycle ↗", "Rendering und Lebenszyklus erkunden ↗"),
    de(i18n"Forms that connect to your model", "Formulare, die mit deinem Modell verbunden sind"),
    de(
      i18n"A field is named by the model, so a misspelt one does not compile. Its constraints come from Scala EE Validation: empty the name or break the address to see them checked as you type.",
      "Ein Feld wird über das Modell benannt, ein Tippfehler kompiliert also nicht. Seine Constraints kommen aus Scala EE Validation: Leere den Namen oder verändere die Adresse, und sie werden schon beim Tippen geprüft."
    ),
    de(i18n"Try the form ↗", "Formular ausprobieren ↗"),
    de(i18n"Data views with room to grow", "Datenansichten, die mitwachsen"),
    de(i18n"TableView highlights", "TableView-Highlights"),
    de(i18n"1,000 rows", "1.000 Zeilen"),
    de(i18n"Virtualized remote ranges", "Virtualisierte Remote-Bereiche"),
    de(i18n"Sortable columns", "Sortierbare Spalten"),
    de(i18n"Resize, reorder and show or hide", "Größe, Reihenfolge und Sichtbarkeit ändern"),
    de(i18n"Multiple selection", "Mehrfachauswahl"),
    de(i18n"Pointer and keyboard focus", "Zeiger- und Tastaturfokus"),
    de(i18n"Interactive book table", "Interaktive Büchertabelle"),
    de(i18n"Remote catalogue · visible rows load on demand", "Remote-Katalog · sichtbare Zeilen werden bei Bedarf geladen"),
    de(i18n"No books found.", "Keine Bücher gefunden."),
    de(
      i18n"Sort a header, select several rows, resize or reorder columns and scroll through remote ranges. This TableView reads the same remote list as the full page.",
      "Sortiere eine Spalte, wähle mehrere Zeilen aus, ändere Größe oder Reihenfolge der Spalten und scrolle durch Remote-Bereiche. Diese TableView liest dieselbe Remote-Liste wie die vollständige Seite."
    ),
    de(i18n"Explore every TableView feature ↗", "Alle TableView-Funktionen ausprobieren ↗"),
    de(i18n"The same DSL on the desktop", "Dieselbe DSL auf dem Desktop"),
    de(i18n"Modena's controls · native look and keyboard", "Die Steuerelemente von Modena · natives Aussehen und Tastatur"),
    de(
      i18n"JavaFX layouts and CSS · spacing, padding, style classes",
      "Layouts und CSS von JavaFX · Abstände, Innenabstände, Style-Klassen"
    ),
    de(i18n"Cells, windows and popovers · on the same kernel", "Zellen, Fenster und Popover · auf demselben Kern"),
    de(
      i18n"scala-ee-ui-javafx is scala-jfx on the common kernel. Its controls are JavaFX's own, and its setters take Property holders directly. JCommander, a JavaFX application, runs on it and builds as a native image.",
      "scala-ee-ui-javafx ist scala-jfx auf dem gemeinsamen Kern. Seine Steuerelemente sind die von JavaFX, und seine Setter nehmen Property-Holder direkt. JCommander, eine JavaFX-Anwendung, läuft darauf und baut als Native Image."
    ),
    de(i18n"Read the JavaFX module ↗", "Das JavaFX-Modul lesen ↗"),
    de(i18n"Routes are application structure", "Routen strukturieren die Anwendung"),
    de(
      i18n"Declarative routes, nested outlets and constrained parameters, with the server's response status set by the router.",
      "Deklarative Routen, verschachtelte Outlets und eingeschränkte Parameter. Den Status der Server-Antwort setzt der Router."
    ),
    de(i18n"Example route hierarchy", "Beispiel einer Routenhierarchie"),
    de(i18n"Follow the route ↗", "Der Route folgen ↗"),
    de(
      i18n"Readable without JavaScript: server content, route links and configured collection pagers. Editing, client validation, virtualization and richer navigation need JavaScript; server-side writes still belong to your application.",
      "Ohne JavaScript lesbar: Server-Inhalte, Routenlinks und konfigurierte Seitenwechsel in Sammlungen. Bearbeitung, Validierung im Browser, Virtualisierung und umfangreichere Navigation benötigen JavaScript. Schreibzugriffe auf dem Server bleiben Aufgabe deiner Anwendung."
    ),
    de(i18n"Architectural choices", "Architekturentscheidungen"),
    de(i18n"A different trade-off", "Eine andere Abwägung"),
    de(
      i18n"The interesting question is which architecture fits your application. Scala EE UI brings one kernel, explicit Properties and application components to the browser and the desktop.",
      "Entscheidend ist, welche Architektur zu deiner Anwendung passt. Scala EE UI bringt einen Kern, explizite Properties und Anwendungskomponenten in den Browser und auf den Desktop."
    ),
    de(
      i18n"These are architecture choices, not a feature ranking. The linked official documentation describes each alternative. Evaluate Scala EE UI's coverage and ecosystem against your project's needs: it is an option for developers who prefer an explicit, typed, application-oriented framework in Scala.",
      "Diese Gegenüberstellung beschreibt Architekturentscheidungen, keine Rangliste von Funktionen. Die verlinkte offizielle Dokumentation erläutert die Alternativen. Prüfe Abdeckung und Ökosystem von Scala EE UI anhand deiner Projektanforderungen: Es richtet sich an Entwickler, die ein explizites, typisiertes, auf Anwendungen ausgerichtetes Framework in Scala suchen."
    ),
    de(
      i18n"Scala.js UI composition with Airstream observables.",
      "Scala.js-Oberflächenkomposition mit Airstream-Observables."
    ),
    de(
      i18n"Consider Scala EE UI for an integrated stack of SSR, forms and controls, and for the same DSL on JavaFX.",
      "Scala EE UI bietet eine gemeinsame Grundlage für SSR, Formulare und Steuerelemente und dieselbe DSL auf JavaFX."
    ),
    de(i18n"A Scala DSL over JavaFX's API and its properties.", "Eine Scala-DSL über der API von JavaFX und seinen Properties."),
    de(
      i18n"Consider Scala EE UI for one DSL and one state model that the browser and JavaFX share.",
      "Scala EE UI bietet eine DSL und ein Zustandsmodell, die Browser und JavaFX teilen."
    ),
    de(
      i18n"JavaScript components, commonly with JSX and TypeScript. Recommended frameworks provide application infrastructure.",
      "JavaScript-Komponenten, häufig mit JSX und TypeScript. Empfohlene Frameworks ergänzen die Anwendungsinfrastruktur."
    ),
    de(
      i18n"Consider Scala EE UI for a Scala implementation, synchronous Properties and controls that share the kernel's lifecycle.",
      "Scala EE UI verbindet eine Implementierung in Scala, synchrone Properties und Steuerelemente mit dem Lebenszyklus des Kerns."
    ),
    de(
      i18n"A reactive JavaScript/TypeScript framework with templates, and optional render functions or JSX.",
      "Ein reaktives JavaScript-/TypeScript-Framework mit Templates sowie optionalen Render-Funktionen oder JSX."
    ),
    de(
      i18n"Consider Scala EE UI for a typed composition DSL whose view models are shared with the server and the desktop.",
      "Scala EE UI bietet eine typisierte Kompositions-DSL, deren View-Models Server und Desktop mitbenutzen."
    ),
    de(i18n"Compare the approaches", "Die Ansätze im Vergleich"),
    de(i18n"Framework comparison", "Framework-Vergleich"),
    de(
      i18n"Authoring models and reasons to consider Scala EE UI alongside four established alternatives",
      "Entwicklungsmodelle und Gründe, Scala EE UI neben vier etablierten Alternativen zu betrachten"
    ),
    de(i18n"Tool", "Werkzeug"),
    de(i18n"Its approach", "Der Ansatz"),
    de(i18n"Where Scala EE UI takes another path", "Wo Scala EE UI einen anderen Weg geht"),
    de(
      i18n"Scala DSL over one kernel, with backends for the DOM, the server's HTML and JavaFX.",
      "Scala-DSL über einem Kern, mit Backends für das DOM, das HTML des Servers und JavaFX."
    ),
    de(
      i18n"Properties, SSR, hydration, forms, CDI and REST from the Scala EE family.",
      "Properties, SSR, Hydration, Formulare, CDI und REST aus der Scala-EE-Familie."
    ),
    de(i18n"Browser", "Browser"),
    de(
      i18n"For a Scala.js project on sbt 2. You need a JDK and sbt; serving the page locally also uses Node.js.",
      "Für ein Scala.js-Projekt mit sbt 2. Du brauchst ein JDK und sbt; zum lokalen Bereitstellen der Seite außerdem Node.js."
    ),
    de(i18n"JavaFX", "JavaFX"),
    de(
      i18n"For a JVM project on sbt 2 with JavaFX 25. OpenJFX comes from Maven Central for your platform.",
      "Für ein JVM-Projekt mit sbt 2 und JavaFX 25. OpenJFX kommt für deine Plattform aus Maven Central."
    ),
    de(i18n"Mount your component", "Deine Komponente einbinden"),
    de(i18n"Complete starter files", "Vollständige Starter-Dateien"),
    de(i18n"New project? Copy the complete starter", "Neues Projekt? Vollständigen Starter kopieren"),
    de(
      i18n"Create these files in an empty folder. The minimal counter uses the browser's own styling.",
      "Lege diese Dateien in einem leeren Ordner an. Der minimale Zähler verwendet die Standarddarstellung des Browsers."
    ),
    de(
      i18n"The counter at the top of this page is the JavaFX view; Main above launches it. The guide shows a complete JavaFX build.",
      "Der Zähler oben auf dieser Seite ist die JavaFX-Ansicht; Main darüber startet sie. Der Guide zeigt einen vollständigen JavaFX-Build."
    ),
    de(i18n"Read the guide ↗", "Den Guide lesen ↗"),
    de(i18n"Run your application", "Deine Anwendung starten"),
    de(i18n"BUILD & SERVE", "BAUEN & BEREITSTELLEN"),
    de(
      i18n"Open http://localhost:8080. Download the starter's files:",
      "Öffne http://localhost:8080. Die Dateien des Starters zum Herunterladen:"
    ),
    de(i18n"RUN", "STARTEN"),
    de(
      i18n"A window opens with the counter. Its look is Modena's, JavaFX's own.",
      "Ein Fenster mit dem Zähler öffnet sich. Es sieht aus wie Modena, das eigene Design von JavaFX."
    ),
    de(i18n"Under the DSL", "Unter der DSL"),
    de(i18n"Native platforms.", "Native Plattformen."),
    de(
      i18n"The kernel keeps the logical tree, its lifecycle, ownership and control flow, and runs on the JVM, Node.js and Scala Native. Each platform keeps its widgets, layout, styling and events: there is no common Button.",
      "Der Kern verwaltet den logischen Baum, seinen Lebenszyklus, Besitz und Kontrollfluss und läuft auf der JVM, auf Node.js und mit Scala Native. Jede Plattform behält ihre Widgets, ihr Layout, ihr Styling und ihre Ereignisse: Es gibt keinen gemeinsamen Button."
    ),
    de(
      i18n"Android and iOS are experimental and follow after 1.0, each after a proof of concept.",
      "Android und iOS sind experimentell und folgen nach 1.0, jeweils nach einem Proof of Concept."
    ),
    de(i18n"Read the architecture ↗", "Die Architektur lesen ↗"),
    de(
      i18n"The browser, the server and JavaFX each render through their own backend onto one kernel, which keeps the tree, its lifecycle and ownership; Scala EE Property, Validation, CDI and JAX-RS lie beneath it.",
      "Browser, Server und JavaFX rendern jeweils über ihr eigenes Backend auf einen Kern, der Baum, Lebenszyklus und Besitz verwaltet; darunter liegen Scala EE Property, Validation, CDI und JAX-RS."
    ),
    de(i18n"DOM and hydration", "DOM und Hydration"),
    de(i18n"Server", "Server"),
    de(i18n"HTML for SSR", "HTML für SSR"),
    de(i18n"Scene graph", "Szenengraph"),
    de(i18n"scala-ee-ui-core · one kernel", "scala-ee-ui-core · ein Kern"),
    de(i18n"Tree / Lifecycle / Ownership / Control flow", "Baum / Lebenszyklus / Besitz / Kontrollfluss"),
    de(i18n"Explore the project", "Das Projekt entdecken"),
    de(i18n"Go beyond the first example", "Mehr als das erste Beispiel"),
    de(i18n"Component showcase", "Komponenten-Showcase"),
    de(
      i18n"Every part of the browser module, live: layout, windows, router, i18n, forms, tables and more.",
      "Jeder Teil des Browser-Moduls, live: Layout, Fenster, Router, i18n, Formulare, Tabellen und mehr."
    ),
    de(i18n"Explore the components →", "Komponenten entdecken →"),
    de(i18n"Sample application", "Beispielanwendung"),
    de(
      i18n"A task board with one shared view model: rendered on the server, hydrated, and calling its service through the JAX-RS client.",
      "Ein Aufgabenboard mit einem gemeinsamen View-Model: auf dem Server gerendert, hydriert und mit seinem Dienst über den JAX-RS-Client verbunden."
    ),
    de(i18n"Read the sample ↗", "Das Beispiel lesen ↗"),
    de(i18n"Current version", "Aktuelle Version"),
    de(i18n"License", "Lizenz"),
    de(i18n"Scala / Scala.js", "Scala / Scala.js"),
    de(i18n"Platforms", "Plattformen"),
    de(i18n"Browser, server, JavaFX", "Browser, Server, JavaFX"),
    de(i18n"Android and iOS", "Android und iOS"),
    de(i18n"Experimental, after 1.0", "Experimentell, nach 1.0"),
    de(i18n"Source & issues", "Quellcode & Issues"),
    de(i18n"The reasoning behind it", "Die Überlegung dahinter"),
    de(i18n"Why Scala EE UI exists", "Warum es Scala EE UI gibt"),
    de(
      i18n"scalajs-ui and scala-jfx had one design and two kernels: the second was a port of the first, on another state system. Scala EE UI keeps one kernel and lets each platform keep what makes it native.",
      "scalajs-ui und scala-jfx hatten ein Design und zwei Kerne: Der zweite war eine Portierung des ersten, auf einem anderen Zustandssystem. Scala EE UI behält einen Kern und lässt jeder Plattform, was sie nativ macht."
    ),
    de(
      i18n"It is a member of the Scala EE family: state is Scala EE Property, forms validate with Scala EE Validation, services are CDI beans and reach the server through the JAX-RS client. Explicit state, owned lifecycles and useful server HTML guide the design.",
      "Es gehört zur Scala-EE-Familie: Zustand ist Scala EE Property, Formulare prüft Scala EE Validation, Dienste sind CDI-Beans und erreichen den Server über den JAX-RS-Client. Expliziter Zustand, klar verwaltete Lebenszyklen und nutzbares Server-HTML bestimmen die Gestaltung."
    ),
    de(i18n"Explore Scala EE UI", "Scala EE UI entdecken"),
    de(
      i18n"One kernel. Choose the platform that fits your application.",
      "Ein Kern. Wähle die Plattform, die zu deiner Anwendung passt."
    ),
    de(i18n"Documentation ↗", "Dokumentation ↗"),
    de(i18n"Back to top ↑", "Nach oben ↑"),
    de(i18n"Copy", "Kopieren"),
    de(i18n"Copied", "Kopiert"),
    de(i18n"Copy failed", "Kopieren fehlgeschlagen")
  )
}
