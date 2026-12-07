package app

import ui.core.component.{AbstractComponent, Runtime}
import ui.core.render.{Cursor, DomCursor, HydratingCursor, SsrCursor}

object Main {
  def boot(root: dom.Element): Unit = {
    val cursor = HydratingCursor.root(dom.document, async)
    Runtime.mount(new App, DomCursor.root(root))
  }
  def hydrate(root: dom.Element): Unit = {
    val cursor = HydratingCursor.root(root)
    Runtime.mount(new App, cursor)
    cursor.completeHydration()
  }
  def view(e: dom.Element): View = View.mount(DomCursor.root(e))
  def ssr(): Future[String] = Runtime.renderToStringAsync(cursor => Runtime.mount(new App))
  def html(): String = {
    val cursor = new SsrCursor()
    Runtime.mount(new App, cursor)
    cursor.collectHtml()
  }
  def later(async: AsyncRenderContext): SsrCursor = new SsrCursor(async)
}
