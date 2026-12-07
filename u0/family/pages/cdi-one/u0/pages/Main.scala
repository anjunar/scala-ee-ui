package u0.pages

import com.anjunar.scalaee.cdi.context.ApplicationScoped
import com.anjunar.scalaee.cdi.se.SeContainerInitializer
import com.anjunar.scalaee.ui.u0.dom.*
import org.scalajs.dom

import scala.scalajs.js

trait Greeting:
  def text: String

@ApplicationScoped class Hello extends Greeting:
  def text: String = "Hello"

/** P0 with the container and one bean: the container's own share of B-U4. */
object Main:
  def main(args: Array[String]): Unit =
    val t0        = dom.window.performance.now()
    val container = SeContainerInitializer().initialize()
    val t1        = dom.window.performance.now()
    val line      = container.select[Greeting].get.text
    dom.window.asInstanceOf[js.Dynamic].__u0cdi = js.Dynamic.literal(bootstrap = t1 - t0)
    val _ = Browser.mount(App.container) {
      CounterList()
      div { classes("cdi"); text(line) }
    }
