package app

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.ssr.SsrRoot
import com.anjunar.scalaee.ui.browser.HydratingRoot
import com.anjunar.scalaee.ui.browser.UiBrowser
import com.anjunar.scalaee.ui.browser.DomRoot
import com.anjunar.scalaee.ui.ssr.UiServer

object Main {
  def boot(root: dom.Element): Unit = {
    val cursor = new HydratingRoot(dom.document, Some(async))
    UiBrowser.render(root)(new App)
  }
  def hydrate(root: dom.Element): Unit = {
    val cursor = new HydratingRoot(root)
    Runtime.mountRoot(new App, cursor, UiBrowser.environment())
    cursor.completeHydration()
  }
  def view(e: dom.Element): View = View.mount(new DomRoot(e))
  def ssr(): Future[String] = Runtime.renderToStringAsync(cursor => Runtime.mount(new App))
  def html(): String = {
    val cursor = new SsrRoot()
    Runtime.mountRoot(new App, cursor, UiServer.environment())
    cursor.collectHtml()
  }
  def later(async: AsyncRenderContext): SsrRoot = new SsrRoot(Some(async))
}
