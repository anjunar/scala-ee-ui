package app

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.{DocumentHead, HeadEntry}
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, render}
import com.anjunar.scalaee.ui.html.Body.body
import com.anjunar.scalaee.ui.html.Head.head
import com.anjunar.scalaee.ui.html.Html
import com.anjunar.scalaee.ui.browser.RequestContext
import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent

/** The whole document, `<html>` included.
  *
  * The demo has no index.html any more. Everything a page needs -- the doctype aside, which carries
  * no attributes and is prepended by the caller -- is rendered here and hydrated from here, so a
  * route describes itself instead of inheriting one build-time head from a template. See REVIEW.md
  * B-1.
  *
  * `clientAssets` is the one exception: the built bundle's file names carry a content hash that
  * only the bundler knows, so they arrive as an argument, the way the request headers do, and
  * become ordinary head entries.
  */
final class AppDocument(
    request: RequestContext,
    initialUrl: String,
    clientAssets: Seq[HeadEntry] = Nil
) extends Html {

  private val documentHead = new DocumentHead

  private[app] val app = new App(request, initialUrl)

  private[app] def ssrStatus: Int = app.ssrStatus

  override def compose(): Unit = {
    if (!Rendering.isBrowser(using this)) {
      val preferences = DesignPreferences.serverPreferences(initialUrl)
      setAttribute("data-design", preferences.design)
      setAttribute("data-color-scheme", preferences.colorScheme)
    }
    DocumentHead.provide(documentHead)(using this)

    render(this) {
      head {}

      body {
        // The container the stylesheet knows; it used to come from index.html. Use a component
        // method here because a generic AttributeDsl call would resolve the outer Html context.
        child(new Root()) {
          child(app) {}
        }
      }
    }
  }

  /** After the body composed, so the bundle's script and stylesheet land behind the metadata the
    * page registered rather than in front of it.
    */
  override def afterCompose(): Unit =
    documentHead.bind(clientAssets*)(using this)

  private final class Root extends ElementComponent {
    val tagName = "div"

    override def compose(): Unit =
      setAttribute("id", "root")
  }
}
