package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.{AnchorPlace, Watch}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.{Button, ElementComponent}
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.viewport.{Overlay, Viewport}
import com.anjunar.scalaee.ui.viewport.Viewport.{WindowConf, WindowPlacement}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** Windows and overlays that the browser places and the user moves (ARCHITECTURE 16.7). */
class RemoteWindowSpec extends AnyFlatSpec with Matchers {

  private def all(component: AbstractComponent): Iterator[AbstractComponent] =
    Iterator(component) ++ component.children.iterator.flatMap(all)

  private final class Shown {
    val page               = new PlayedPage
    var viewport: Viewport = null
    page.open(new Page({ viewport = Viewport.viewport {} }))
    def element(name: String): ElementComponent = all(viewport).collectFirst {
      case element: ElementComponent if element.attribute("class").exists(_.split(" ").contains(name)) => element
    }.get
    def open(conf: WindowConf): WindowConf = page.turn(Viewport.addWindow(conf)(using viewport))
    def style(name: String): String        = page.shown(element("ui-window")).style(name).getOrElse("")
  }

  "A window" should "be placed by the browser, and be where the user moves it" in {
    val shown = new Shown
    import shown.*
    val conf   = open(WindowConf("Offer", placement = WindowPlacement.Centered) { text("body") {} })
    val window = element("ui-window")
    val number = page.browser.watching(Watch.Window, window).head
    page.browser.watches(number).numbers shouldBe List(1.0, 1.0, 72.0, 0.0)

    page.tells(window, Watch.Window, 240, 180, 520, 360, 0)
    (conf.leftPx.get, conf.topPx.get) shouldBe (240.0, 180.0)
    // The browser has it there already.
    page.batches.last should not include "240px"

    page.tells(window, Watch.Window, 300, 200, 600, 400, 1)
    (conf.leftPx.get, conf.topPx.get, conf.widthProperty.get, conf.heightProperty.get) shouldBe (300.0, 200.0, 600.0, 400.0)
    page.turn(conf.leftPx.set(20))
    style("left") shouldBe "20px"

    // Shown again, it is where the user has left it.
    page.turn(Viewport.hideWindow(conf))
    page.turn(Viewport.showWindow(conf))
    page.browser.watching(Watch.Window, window) shouldBe Seq(number)
    page.errors shouldBe empty
  }

  it should "be placed anew when it is shown again and nobody has moved it" in {
    val shown = new Shown
    import shown.*
    val conf   = open(WindowConf("Offer", placement = WindowPlacement.Centered) { text("body") {} })
    val window = element("ui-window")
    val before = page.browser.watching(Watch.Window, window)
    page.turn(Viewport.hideWindow(conf))
    page.turn(Viewport.showWindow(conf))
    val after  = page.browser.watching(Watch.Window, window)
    after should have size 1
    after should not be before
    page.browser.watches(after.head).numbers.head shouldBe 1.0
  }

  it should "keep the height of its content" in {
    val shown = new Shown
    import shown.*
    val conf   = open(WindowConf("Offer", autoHeight = true) { text("body") {} })
    page.browser.watches(page.browser.watching(Watch.Window, element("ui-window")).head).numbers.last shouldBe 1.0
    page.tells(element("ui-window"), Watch.Window, 72, 72, 520, 0, 0)
    style("height") shouldBe "auto"
    conf.heightProperty.get shouldBe 360.0
  }

  "An overlay" should "be at its anchor, as wide as the browser says" in {
    val page                    = new PlayedPage
    val isOpen                  = Property(false)
    var anchor: Button          = null
    var overlay: Overlay        = null
    page.open(new Page({
      val _ = Viewport.viewport {
        anchor = button("open") {
          when(isOpen) { val _ = Overlay.overlay(None)({ overlay = summon[Overlay]; text("list") {} }) }
        }
      }
    }))
    page.turn(isOpen.set(true))
    val watch = page.browser.watches(page.browser.watching(Watch.Anchor, overlay).head)
    watch.nodes(1) shouldBe page.shown(anchor)
    AnchorPlace.of(watch.numbers).width shouldBe AnchorPlace.Absent
    page.tells(overlay, Watch.Anchor, 180)
    overlay.effectiveWidthProperty.get shouldBe 180.0
    page.turn(isOpen.set(false))
    page.browser.watches shouldBe empty
    page.errors shouldBe empty
  }
}
