package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.{HydratingRoot, UiBrowser}
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.ssr.UiServer
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.svg.G.g
import com.anjunar.scalaee.ui.svg.Path.path
import com.anjunar.scalaee.ui.svg.{Rect, Svg}
import com.anjunar.scalaee.ui.svg.Rect.rect
import com.anjunar.scalaee.ui.svg.Svg.svg
import org.scalajs.dom

import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** Test application only (test/svg.spec.mjs): a drawing that is made in the browser, and the same one from a server. */
@JSExportTopLevel("svgFixtures")
object SvgFixtures {
  private val more: Property[Boolean] = Property(false)
  private var page: AbstractComponent = null
  private var bar: Rect               = null
  private var hydration: HydratingRoot = null

  private final class Page extends AbstractCustomComponent {
    override def compose(): Unit = {
      given AbstractComponent = this
      div {
        svg {
          summon[Svg].setAttribute("viewBox", "0 0 10 10")
          g { bar = rect { summon[Rect].setAttribute("width", "50%") } }
          when(more) { path() }
        }
      }
    }
  }

  @JSExport def mount(target: dom.Element): Unit = page = UiBrowser.render(target)(new Page)
  @JSExport def serve(target: dom.Element): Unit = target.innerHTML = UiServer.renderToString()(new Page)
  @JSExport def hydrate(target: dom.Element): Unit = {
    hydration = new HydratingRoot(target)
    page = Runtime.mountRoot(new Page, hydration, UiBrowser.environment())
    hydration.completeHydration()
  }
  @JSExport def showMore(on: Boolean): Unit                 = more.set(on)
  @JSExport def style(name: String, value: String): Unit    = bar.setStyle(name, value)
  @JSExport def unstyle(name: String): Unit                 = bar.removeStyle(name)
  @JSExport def styleOf(name: String): String               = bar.host.style(name).getOrElse("")
  @JSExport def dispose(): Unit                             = { Runtime.unmount(page); more.set(false) }
}
