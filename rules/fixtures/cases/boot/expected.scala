package app

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}

object Main {
  def boot(root: dom.Element): Unit = {
    val cursor = HydratingCursor.root(dom.document, async)
    Runtime.mount(new App, DomCursor.root(root))
  }
  def ssr(): Future[String] = Runtime.renderToStringAsync(cursor => Runtime.mount(new App))
}
