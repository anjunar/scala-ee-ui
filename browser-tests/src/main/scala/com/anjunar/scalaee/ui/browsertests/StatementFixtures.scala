package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.{HydratingRoot, UiBrowser}
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.ssr.UiServer
import com.anjunar.scalaee.ui.statement.{foreach, whenElse}
import org.scalajs.dom

import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** Test application only (test/hydration.spec.mjs). A statement claims the server's nodes of its range while it
  * composes; what it mounts after that, while the hydration is still open, is inserted, as 1.x's mount point inserted
  * after its initial composition. The router's adopted route is one case of it; a condition and a list are the plain
  * ones.
  */
@JSExportTopLevel("statementFixtures")
object StatementFixtures {
  private var flag: Property[Boolean]     = null
  private var rows: ListProperty[String]  = null
  private var root: HydratingRoot         = null
  private var page: AbstractComponent     = null

  private final class Page(on: Property[Boolean], items: ListProperty[String]) extends AbstractCustomComponent {
    override def compose(): Unit = {
      given AbstractComponent = this
      whenElse(on) { text("an") {} } { text("aus") {} }
      foreach(items) { row => text(s"[$row]") {} }
    }
  }

  /** The server's render: the condition `on`, the rows `items`. */
  @JSExport def serve(target: dom.Element, on: Boolean, items: String): Unit = {
    val page = new Page(Property(on), ListProperty(items.split(",").filter(_.nonEmpty).toSeq*))
    target.innerHTML = UiServer.renderToString()(page)
  }

  /** Hydrates the server's render with the same state; the hydration stays open until `complete`. */
  @JSExport def hydrate(target: dom.Element, on: Boolean, items: String): Unit = {
    flag = Property(on)
    rows = ListProperty(items.split(",").filter(_.nonEmpty).toSeq*)
    root = new HydratingRoot(target)
    page = Runtime.mountRoot(new Page(flag, rows), root, UiBrowser.environment())
  }

  @JSExport def flip(on: Boolean): Unit = flag.set(on)
  @JSExport def add(row: String): Unit  = rows.add(row)
  @JSExport def complete(): Unit        = root.completeHydration()
  @JSExport def dispose(): Unit         = Runtime.unmount(page)
}
