package app

import com.anjunar.scalaee.ui.browser.AsyncRenderContext
import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.i18n.I18nRuntime
import com.anjunar.scalaee.ui.browser.RequestContext
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import org.scalatest.flatspec.AsyncFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.ExecutionContext
import scala.concurrent.Future
import scala.scalajs.concurrent.JSExecutionContext
import com.anjunar.scalaee.ui.html.HeadEntry

/** The seam where SSR, the router, i18n, the theme and the request context meet.
  *
  * Every module below has tests; this layer had none, which is why P4-1 (hydration against async
  * loaders) and the empty-text hydration fault both got as far as they did.
  *
  * Hydration itself is not exercised here but in the site's Playwright suite (`site/test`, UI8 D3).
  * What is covered is the server half plus the router driving the mounted tree.
  *
  * UI8 moved this suite from 1.1.7 through the rule set and finished it by hand: a tree is mounted
  * into an `SsrRoot` with the environment of the URL's locale, as `Main.render` mounts it, where 1.x
  * mounted it into an `SsrCursor`; `/` is the landing page (D4), so what 1.1.7 asked of its start
  * page is asked of `/overview`; the product is Scala EE UI at `/scala-ee-ui`.
  */
class AppSsrSpec extends AsyncFlatSpec with Matchers {

  // The /rendering route resolves through setTimeout. ScalaTest's serial context cannot drive a
  // macrotask, so the suite runs on the JS queue instead.
  override implicit def executionContext: ExecutionContext =
    JSExecutionContext.queue

  private def desktopRequest: RequestContext =
    RequestContext.withUserAgent(
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120 Safari/537.36"
    )

  private def documentFor(request: RequestContext, url: String): AppDocument =
    new AppDocument(request, url)

  /** The server's render of `document`, which starts at `url`, as `Main.render` makes it. */
  private def render(document: AppDocument, url: String): Future[String] =
    UiServer.renderToStringAsync(UiServer.environment(Main.i18nFor(url)))(document)

  private def render(url: String): Future[String] =
    render(documentFor(desktopRequest, url), url)

  private def mountedInto(
      root: SsrRoot,
      url: String,
      request: RequestContext = desktopRequest
  ): AppDocument =
    Runtime.mountRoot(documentFor(request, url), root, UiServer.environment(Main.i18nFor(url)))

  private def mounted(url: String, request: RequestContext = desktopRequest): AppDocument =
    mountedInto(new SsrRoot(), url, request)

  "SSR" should "render the start route to the same HTML twice" in {
    for {
      first  <- render("/")
      second <- render("/")
    } yield {
      first should include("class=\"app-shell\"")
      // The landing page takes the shell's whole width, and the server says so: the rail is not shown and then hidden.
      first should include("class=\"shell--landing shell\"")
      first should include("id=\"hero-title\"")
      second shouldBe first
    }
  }

  it should "render the overview with its title and a closed drawer" in {
    render("/overview").map { html =>
      html should include("class=\"app-shell\"")
      html should include("<h1 class=\"showcase-page__title\">Welcome to")
      html should not include "ui-drawer--open"
    }
  }

  it should "render every design preview with semantic controls and isolated state" in {
    Future
      .sequence(
        for {
          design <- Seq("atlas", "flora", "terra", "ember")
          scheme <- Seq("light", "dark")
        } yield render(s"/overview?design=$design&colorScheme=$scheme")
          .map { html =>
            html should include(s"data-design=\"$design\" data-color-scheme=\"$scheme\"")
            html should include(s"<option value=\"$design\" selected=\"\">")
            html should include(s"<option value=\"$scheme\" selected=\"\">")
            html should include("<details open=\"\">")
            html should include("<main class=\"app-main\" id=\"main-content\">")
            html should include("<span class=\"preferences__status\" role=\"status\">")
          }
      )
      .map(_ => succeed)
  }

  it should "render route metadata in the document head" in {
    render("/de/router").map { html =>
      html should startWith(
        "<html data-design=\"ember\" data-color-scheme=\"dark\" lang=\"de\"><head>"
      )
      html should include("<div id=\"root\"><app>")
      html should include("<title data-ui-head=\"title\">Router | Scala EE UI</title>")
      html should include(
        "<link data-ui-head=\"link:canonical\" rel=\"canonical\" href=\"https://anjunar.github.io/scala-ee-ui/de/router/\">"
      )
      html should include("hreflang=\"de\"")
      html should not include "%SITE_"
    }
  }

  it should "keep document head entries and assets in stable order" in {
    val assets = Seq(
      HeadEntry(
        "asset:0",
        "link",
        Seq("rel" -> "stylesheet", "href" -> "/assets/app.css")
      ),
      HeadEntry(
        "asset:1",
        "script",
        Seq("type" -> "module", "src" -> "/assets/app.js")
      )
    )

    render(new AppDocument(desktopRequest, "/en/", assets), "/en/").map { html =>
      html
        .indexOf("data-ui-head=\"title\"") should be < html.indexOf("data-ui-head=\"asset:0\"")
      html should include(
        "<link data-ui-head=\"asset:0\" rel=\"stylesheet\" href=\"/assets/app.css\">"
      )
      html should include(
        "<script data-ui-head=\"asset:1\" type=\"module\" src=\"/assets/app.js\"></script>"
      )
    }
  }

  it should "render an asynchronous route once its loader completed" in {
    render("/rendering").map { html =>
      html should include("class=\"app-shell\"")
      html should not include "ui:Route:pending"
    }
  }

  // The editor's page returns with scalajs-ember's port (Q-U5, 19.2; UI8 step 6), and these two with it.
  ignore should "render the Markdown editor writable with external mode actions" in {
    render("/editor").map { html =>
      html should include("data-scalajs-ui-editor-format=\"markdown\"")
      html should include(
        "<textarea class=\"scalajs-ui-editor__markdown-textarea\" name=\"article\""
      )
      html should include("Readonly")
      html should include("Markdown")
      html should not include "scalajs-ui-editor__markdown-actions"
    }
  }

  ignore should "render the Markdown editor as a textarea for the editable query" in {
    render("/editor?article.editor=editable").map { html =>
      html should include(
        "<textarea class=\"scalajs-ui-editor__markdown-textarea\" name=\"article\""
      )
      html should not include "scalajs-ui-editor__markdown-actions"
    }
  }

  it should "render the router demo child inside its parent route" in {
    render("/router/user/42").map { html =>
      html should include("Router &amp; route model")
      html should include("Nested route demo")
      html should include("Explicit route context")
      html should include("<div class=\"showcase-metric__label\">42</div>")
    }
  }

  it should "answer 200 for a known route and 404 for an unknown one" in {
    // The status only exists once the router composed, so the app has to be mounted first.
    mounted("/").ssrStatus shouldBe 200
    mounted("/no-such-page").ssrStatus shouldBe 404
  }

  it should "forward an unknown route to the localized error page without changing the request" in {
    val document = documentFor(desktopRequest, "/de/no-such-page")

    render(document, "/de/no-such-page").map { html =>
      document.ssrStatus shouldBe 404
      html should include("Seite nicht gefunden")
      html should include("Zur Übersicht")

      // A forward, not a navigation: the router still holds the path that was asked for.
      document.app.appRouter.state.get.browserPath shouldBe "/scala-ee-ui/de/no-such-page"

      // And the head says so -- no canonical, no hreflang, not indexable.
      html should include(
        "<meta data-ui-head=\"meta:name=robots\" name=\"robots\" content=\"noindex, nofollow\">"
      )
      html should not include "rel=\"canonical\""
      html should not include "hreflang"
    }
  }

  it should "answer the error route with its own status when it is reached directly" in {
    val document = documentFor(desktopRequest, "/404")

    render(document, "/404").map { html =>
      // This is the render the prerender writes to 404.html.
      document.ssrStatus shouldBe 404
      html should include("Page not found")
    }
  }

  "The app" should "publish request, i18n and theme through the component context" in {
    val app = mounted("/").app

    RequestContext.current(using app) should not be empty
    I18nRuntime.current(using app) should not be empty
    AppTheme.current(using app) should not be empty

    AppTheme.current(using app).map(_.modeProperty.get) shouldBe Some(AppTheme.Mode.Dark)
  }

  it should "give every instance its own theme, not a shared one" in {
    val first  = mounted("/").app
    val second = mounted("/").app

    val firstTheme  = AppTheme.current(using first).get
    val secondTheme = AppTheme.current(using second).get

    firstTheme should not be theSameInstanceAs(secondTheme)

    firstTheme.set(AppTheme.Mode.Light)

    firstTheme.modeProperty.get shouldBe AppTheme.Mode.Light
    secondTheme.modeProperty.get shouldBe AppTheme.Mode.Dark
  }

  it should "carry a mobile user agent through to the request context" in {
    val mobile = RequestContext.withUserAgent(
      "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148"
    )

    RequestContext.current(using mounted("/", mobile).app).map(_.isMobile) shouldBe Some(true)
  }

  it should "update sidebar section titles when the locale changes" in {
    val root     = new SsrRoot()
    val document = mountedInto(root, "/overview")

    root.collectHtml() should include(">Foundation<")

    document.app.appRouter.navigate("/de/overview")

    root.collectHtml() should include(">Grundlagen<")
    root.collectHtml() should not include ">Foundation<"
  }

  it should "organize navigation by the shared product capabilities" in {
    render("/overview").map { html =>
      // 1.1.7 ended with the editor's zone, which returns with scalajs-ember's port (UI8 step 6), and switched in its
      // toolbar between the Scala and the TypeScript demo; the facade ended with 1.x (2.0, Q-U4).
      val zones = Seq(
        "Welcome",
        "Interaction",
        "Architecture",
        "Foundation",
        "Runtime",
        "Composition",
        "Forms",
        "Data"
      )
      val positions = zones.map(zone => html.indexOf(s">$zone<"))

      all(positions) should be >= 0
      positions shouldBe positions.sorted
    }
  }

  "The router" should "change the rendered tree on navigation" in {
    val async    = new AsyncRenderContext()
    val root     = new SsrRoot(Some(async))
    val document = mountedInto(root, "/overview")

    async.drain().flatMap { _ =>
      val before = root.collectHtml()
      before should include("Welcome to")

      document.app.appRouter.navigate("/button")

      async.drain().map { _ =>
        val after = root.collectHtml()
        after should not be before
        after should not include "Welcome to"
        document.ssrStatus shouldBe 200
      }
    }
  }
}
