package u0.pages

import com.anjunar.scalaee.cdi.context.RequestContextController
import com.anjunar.scalaee.cdi.se.{SeContainer, SeContainerInitializer}
import com.anjunar.scalaee.ui.u0.dom.*
import org.scalajs.dom

import scala.scalajs.js
import scala.scalajs.js.annotation.JSExportTopLevel

/** P4: P0 with the CDI container and ten beans (B-U4). The page is one request (2.0, 10.3). The bootstrap's time is
  * left in `window.__u0cdi` for the harness; `cycles` starts and closes further containers.
  */
object Main:
  private var running: SeContainer = null

  def main(args: Array[String]): Unit =
    val t0        = dom.window.performance.now()
    val container = SeContainerInitializer().initialize()
    val t1        = dom.window.performance.now()
    container.select[RequestContextController].get.activate()
    val header = container.select[Header].get
    val line   = header.text()
    val t2     = dom.window.performance.now()
    running = container
    dom.window.asInstanceOf[js.Dynamic].__u0cdi = js.Dynamic.literal(bootstrap = t1 - t0, firstUse = t2 - t1)
    val _ = Browser.mount(App.container) {
      CounterList()
      div { classes("cdi"); text(line) }
    }

  /** Closes the page's container, then starts and closes `n` containers; the time of each start. */
  @JSExportTopLevel("cycles")
  def cycles(n: Int): js.Array[Double] =
    if running != null then
      running.close()
      running = null
    val times = js.Array[Double]()
    var i     = 0
    while i < n do
      val t0 = dom.window.performance.now()
      val c  = SeContainerInitializer().initialize()
      times.push(dom.window.performance.now() - t0)
      c.close()
      i += 1
    times
