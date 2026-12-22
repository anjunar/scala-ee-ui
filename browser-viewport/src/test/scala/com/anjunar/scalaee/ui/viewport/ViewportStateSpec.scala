package com.anjunar.scalaee.ui.viewport

import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.html.ClassDsl.{classes, classes_=}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class ViewportStateSpec extends AnyFlatSpec with UiSuite with Matchers {

  "Viewport state" should "be isolated per mounted Viewport" in {
    val cursorA             = new SsrRoot()
    val cursorB             = new SsrRoot()
    var viewportA: Viewport = null
    var viewportB: Viewport = null

    val rootA = Runtime.mountRoot(new ViewportRoot(value => viewportA = value), cursorA, UiServer.environment())
    val rootB = Runtime.mountRoot(new ViewportRoot(value => viewportB = value), cursorB, UiServer.environment())

    val windowA = Viewport.addWindow(Viewport.WindowConf("A") {})(using viewportA)
    Viewport.notify("only A", durationMs = 60000)(using viewportA)

    viewportA.windows.snapshot shouldBe Seq(windowA)
    viewportA.notifications.snapshot.map(_.message.get) shouldBe Seq("only A")
    viewportB.windows.snapshot shouldBe empty
    viewportB.notifications.snapshot shouldBe empty
    cursorA.collectHtml() should include("only A")
    cursorB.collectHtml() should not include "only A"

    val windowB = Viewport.addWindow(Viewport.WindowConf("B") {})(using viewportB)
    windowA.id shouldBe "window-1"
    windowB.id shouldBe "window-1"

    Runtime.unmount(rootA)
    viewportA.windows.snapshot shouldBe empty
    viewportA.notifications.snapshot shouldBe empty
    viewportB.windows.snapshot shouldBe Seq(windowB)

    Runtime.unmount(rootB)
    viewportB.windows.snapshot shouldBe empty
  }

  it should "reject moving a registered configuration to another Viewport" in {
    var viewportA: Viewport = null
    var viewportB: Viewport = null
    val rootA = Runtime.mountRoot(new ViewportRoot(value => viewportA = value), new SsrRoot(), UiServer.environment())
    val rootB = Runtime.mountRoot(new ViewportRoot(value => viewportB = value), new SsrRoot(), UiServer.environment())
    val conf  = Viewport.WindowConf("owned by A") {}

    Viewport.addWindow(conf)(using viewportA)

    val error = intercept[IllegalStateException] {
      Viewport.addWindow(conf)(using viewportB)
    }
    error.getMessage should include("another Viewport")
    viewportA.windows.snapshot shouldBe Seq(conf)
    viewportB.windows.snapshot shouldBe empty

    Runtime.unmount(rootA)
    Runtime.unmount(rootB)
  }

  it should "stack later notifications structurally after an earlier one is removed" in {
    val cursor             = new SsrRoot()
    var viewport: Viewport = null
    val root               = Runtime.mountRoot(new ViewportRoot(value => viewport = value), cursor, UiServer.environment())
    val first              = Viewport.notify("A", durationMs = 60000)(using viewport)
    val second             = Viewport.notify("B", durationMs = 60000)(using viewport)
    val third              = Viewport.notify("C", durationMs = 60000)(using viewport)

    viewport.notifications.removeAt(0) shouldBe first
    first.detachFrom(viewport)
    val fourth = Viewport.notify("D", durationMs = 60000)(using viewport)

    viewport.notifications.snapshot shouldBe Seq(second, third, fourth)

    val html = cursor.collectHtml()
    html should include("scalajs-ui-viewport-notification-host")
    html should not include "top:"
    html.indexOf("B") should be < html.indexOf("C")
    html.indexOf("C") should be < html.indexOf("D")

    Runtime.unmount(root)
  }

  "A viewport's body" should "be rendered into its content host, before its windows and notifications" in {
    // 1.1.7's markup (B-UI3): the body's components are inside scalajs-ui-viewport__content, while a setter of the body
    // such as classes reaches the viewport itself. The site's router outlet is such a body (UI8).
    val html = UiServer.renderToString()(new ElementComponent {
      override val tagName: String = "main"
      override def compose(): Unit =
        render(this) {
          Viewport.viewport {
            classes = Seq("app-content-viewport")
            div { classes = Seq("page"); text("Page") {} }
          }
        }
    })

    html should include("""class="scalajs-ui-viewport app-content-viewport"""")
    html should include regex """class="scalajs-ui-viewport__content"[^>]*><div class="page">Page</div></div>"""
    html.indexOf("Page") should be < html.indexOf("scalajs-ui-viewport-notification-host")
  }

  private final class ViewportRoot(capture: Viewport => Unit) extends ElementComponent {
    override val tagName: String = "main"

    override def compose(): Unit =
      render(this) {
        capture(Viewport.viewport {})
      }
  }
}
