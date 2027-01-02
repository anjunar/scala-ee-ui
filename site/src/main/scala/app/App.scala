package app

import app.AppTheme.Mode
import app.pages.*
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.DocumentHead
import com.anjunar.scalaee.ui.html.ClassDsl.{classIf, classes}
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.dsl.DslLayer.child
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.html.Anchor.*
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.Drawer
import com.anjunar.scalaee.ui.html.Drawer.*
import com.anjunar.scalaee.ui.html.HBox.hbox
import com.anjunar.scalaee.ui.html.Image.*
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.VBox.vbox
import com.anjunar.scalaee.ui.browser.RequestContext
import com.anjunar.scalaee.ui.i18n.{I18nRuntime, RuntimeMessage, i18n}
import com.anjunar.scalaee.ui.viewport.Viewport.viewport
import com.anjunar.scalaee.ui.router.Router
import com.anjunar.scalaee.ui.router.Router.router
import com.anjunar.scalaee.ui.router.RouterLink.*
import com.anjunar.scalaee.ui.router.RouterConfig
import org.scalajs.dom

import scala.concurrent.ExecutionContext.Implicits.global
import com.anjunar.scalaee.ui.router.RouteContext
import com.anjunar.scalaee.ui.html.ElementComponent

class App(
    request: RequestContext,
    initialUrl: String | Null = null
) extends ElementComponent {

  val tagName = "app"

  private val routerConfig = App.routerConfig

  private val initialLocation =
    Option(initialUrl).getOrElse("/")

  private val appTheme =
    AppTheme.forEnvironment(initialLocation)

  // The root's runtime, which the boot code gave to the environment in the URL's locale (6.6).
  private def i18nRuntime: I18nRuntime = environment.i18n

  private val navigationEntries =
    Seq(
      NavEntry(i18n"Welcome", i18n"Discover", i18n"Scala EE UI at a glance", "/overview"),
      NavEntry(i18n"Interaction", i18n"Actions", i18n"The pulse of the app", "/button"),
      NavEntry(i18n"Interaction", i18n"Images", i18n"Visual identity", "/image"),
      NavEntry(i18n"Architecture", i18n"Layout", i18n"Room for design", "/layout"),
      NavEntry(i18n"Architecture", i18n"Windows", i18n"Room for focus", "/window"),
      NavEntry(i18n"Architecture", i18n"Viewport", i18n"Notifications and windows", "/viewport"),
      NavEntry(i18n"Foundation", i18n"Router", i18n"Paths, locale and loaders", "/router"),
      NavEntry(i18n"Foundation", i18n"i18n", i18n"Toolbar locale meets URL locale", "/i18n"),
      NavEntry(
        i18n"Runtime",
        i18n"Rendering",
        i18n"SSR, hydration and shell stability",
        "/rendering"
      ),
      NavEntry(i18n"Runtime", i18n"State", i18n"Reactive properties in plain sight", "/state"),
      NavEntry(
        i18n"Composition",
        i18n"Tabs",
        i18n"Panel lifecycle and keyboard selection",
        "/tabs"
      ),
      NavEntry(
        i18n"Composition",
        i18n"Calendar",
        i18n"Months, days and keyboard selection",
        "/calendar"
      ),
      NavEntry(
        i18n"Composition",
        i18n"Carousel",
        i18n"Looping slides and lifecycle-bound autoplay",
        "/carousel"
      ),
      NavEntry(i18n"Forms", i18n"Forms", i18n"Control registration and context", "/forms"),
      NavEntry(
        i18n"Forms",
        i18n"Image cropper",
        i18n"Upload, crop and thumbnail binding",
        "/image-cropper"
      ),
      NavEntry(
        i18n"Forms",
        i18n"ComboBox",
        i18n"Typed selection and stable identity",
        "/combo-box"
      ),
      NavEntry(i18n"Data", i18n"Table", i18n"Reactive rows and remote ranges", "/table"),
      NavEntry(
        i18n"Data",
        i18n"DataGrid",
        i18n"Virtual cards and remote ranges",
        "/data-grid"
      ),
      NavEntry(
        i18n"Data",
        i18n"VirtualList",
        i18n"Variable-height visible ranges",
        "/virtual-list"
      ),
      NavEntry(i18n"Data", i18n"Charts", i18n"Lines and bars that follow their data", "/charts"),
      // The editor is scalajs-ember's module scalajs-ember-control (Q-U5, 19.2; UI8).
      NavEntry(
        i18n"Editor",
        i18n"Editor",
        i18n"Markdown values and composable plugins",
        "/editor"
      )
    )

  private val routes =
    AppRoutes.routes

  private[app] val appRouter =
    new Router(routes, initialLocation, routerConfig)

  private[app] def ssrStatus: Int =
    appRouter.responseStatus.get

  override def compose(): Unit = {
    RequestContext.provide(request)(using this)
    AppTheme.provide(appTheme)(using this)
    Router.provide(appRouter)(using this)

    appTheme.install(this)
    render(this) {
      div {
        classes = Seq("app-shell")
        app.AppElement.element("header") {
          classes = Seq("site-header")
          routerLink("/") { classes = Seq("brand"); text("Scala EE UI") {} }
          // 1.x switched here between its Scala and TypeScript demos; the facade ended with 1.x (2.0, Q-U4). The landing
          // page hides the rail, so the header leads to the components.
          hbox {
            classes = Seq("site-header__links")
            routerLink("/overview") { text(i18n"Components") {} }
            routerLink() { href = SiteConfig.codeRepository; text("GitHub") {} }
          }
          button(AppI18n.localeLabel(i18nRuntime.locale)) {
            classes = Seq("locale-choice")
            onClick { _ => switchLocale() }
          }
          child(new PreferenceControls(appTheme)) {}
        }
        div {
          classes = Seq("shell")
          // The landing page (UI8, D4) is the product's page: it takes the shell's whole width, without the rail.
          classIf("shell--landing", appRouter.state.map(_.path == "/"))
          app.AppElement.element("nav") {
            classes = Seq("rail")
            summon[AppElement].setAttribute("aria-label", "Components")
            app.AppElement.element("details") {
              summon[AppElement].setAttribute("open", "")
              app.AppElement.element("summary") { text(i18n"Components") {} }
              div {
                classes = Seq("app-sidebar__nav")
                navigationEntries.map(_.zoneMessage.key.source).distinct.foreach { zone =>
                  val entries = navigationEntries.filter(_.zoneMessage.key.source == zone)
                  div {
                    classes = Seq("app-nav-group")
                    div {
                      classes = Seq("app-sidebar__section-title"); text(entries.head.zoneMessage) {}
                    }
                    entries.foreach { entry =>
                      routerLink(entry.path) {
                        classes = Seq("app-nav-link")
                        text(entry.titleMessage) {}
                      }
                    }
                  }
                }
              }
            }
          }
          app.AppElement.element("main") {
            classes = Seq("app-main")
            summon[AppElement].setAttribute("id", "main-content")
            viewport {
              classes = Seq("app-content-viewport")
              child(appRouter) {}
            }
          }
        }
        app.AppElement.element("footer") {
          classes = Seq("app-footer")
          text(i18n"Scala EE UI · the browser, the server and JavaFX · one kernel.") {}
          routerLink() { href = SiteConfig.codeRepository; text("GitHub") {} }
          text(s"v${app.landing.LandingSources.release}") {}
        }
      }
    }

    // After the tree composed, so the router already carries the resolved state and the head is
    // written once with the right values instead of first with the placeholder ones.
    new AppHead(
      DocumentHead.requireCurrent(using this),
      appRouter,
      i18nRuntime,
      navigationEntries
    ).install(this)
  }

  private def switchLocale(): Unit = {
    val nextLocale =
      i18nRuntime.locale.get match {
        case AppI18n.German => AppI18n.English
        case _              => AppI18n.German
      }

    val router = Router.current(using this).get

    router.navigate(
      router.localizedPath(router.state.get.path, nextLocale),
      replace = true
    )
  }

}

object App {

  /** The router's configuration, which the boot code needs too: the locale a root starts with is the URL's under its
    * base path (`Router.localeOf`).
    */
  val routerConfig: RouterConfig =
    RouterConfig(
      basePath = SiteConfig.basePath,
      onFailure = AppRouterBoundaries.onFailure,
      renderErrorsOnServer = true
    )
}
