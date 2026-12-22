package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.{ElementSize, Watch}
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.EventDsl.{on, onSize, onVisible}
import com.anjunar.scalaee.ui.html.{Button, ElementComponent}
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.remote.Tag.tag
import com.anjunar.scalaee.ui.statement.when
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.concurrent.ExecutionContext

/** What only the browser knows, how large and where, and what it is to do (ARCHITECTURE 16.7). */
class SensesSpec extends AnyFlatSpec with Matchers {

  "An element's size" should "come from the browser as long as somebody wants it" in {
    val page     = new PlayedPage
    val seen     = mutable.ArrayBuffer.empty[ElementSize]
    val isShown  = Property(true)
    var box: Tag = null
    page.open(new Page({
      when(isShown) { box = tag("section") { onSize(seen += _) } }
      text("after") {}
    }))
    page.browser.watches should have size 1
    page.tells(box, Watch.Size, 200, 100.5, 180, 90)
    seen.toSeq shouldBe Seq(new ElementSize(200, 100.5, 180, 90))

    // One that has come and gone within a turn was never there.
    page.turn { isShown.set(false); isShown.set(true); isShown.set(false) }
    page.browser.watches shouldBe empty
    page.turn(isShown.set(true))
    page.tells(box, Watch.Size, 1, 2, 3, 4)
    seen.last shouldBe new ElementSize(1, 2, 3, 4)
    page.errors shouldBe empty
  }

  it should "be told once to whoever measures" in {
    val page     = new PlayedPage
    val seen     = mutable.ArrayBuffer.empty[ElementSize]
    var box: Tag = null
    page.open(new Page({ box = tag("section") {} }))
    page.browser.watches shouldBe empty
    page.turn(box.host.measure().foreach(seen += _)(using ExecutionContext.parasitic))
    page.tells(box, Watch.Size, 200, 100, 180, 90)
    seen.toSeq shouldBe Seq(new ElementSize(200, 100, 180, 90))
    page.browser.watches shouldBe empty
  }

  it should "be nobody's when its watch is over, and an error's when it is none" in {
    val page     = new PlayedPage
    val isShown  = Property(true)
    var box: Tag = null
    page.open(new Page({ when(isShown) { box = tag("section") { onSize(_ => throw new IllegalStateException("too small")) } } }))
    page.tells(box, Watch.Size, 1, 1, 1, 1)
    page.errors.toSeq shouldBe Seq("on what the browser told of <section>: too small")
    // The browser tells before it knows that nobody wants it any more.
    val number  = page.browser.watching(Watch.Size, box).head.toDouble
    val message = page.browser.reports(Seq(number, 2, 2, 2, 2))
    page.turn(isShown.set(false))
    page.receive(message)
    page.errors should have size 1

    page.turn(isShown.set(true))
    val next = page.browser.watching(Watch.Size, box).head.toDouble
    a[RemoteProtocolException] should be thrownBy page.receive(page.browser.reports(Seq(next, 1)))
  }

  "An element's place" should "be known as in sight or not" in {
    val page     = new PlayedPage
    val seen     = mutable.ArrayBuffer.empty[Boolean]
    var box: Tag = null
    page.open(new Page({ box = tag("section") { onVisible(seen += _) } }))
    page.tells(box, Watch.Visible, 1)
    page.tells(box, Watch.Visible, 0)
    seen.toSeq shouldBe Seq(true, false)
  }

  "A page" should "scroll, focus and select in the browser" in {
    val page       = new PlayedPage
    var add: Button = null
    var box: Tag    = null
    page.open(new Page({
      add = button("add") { summon[Button].onClickHandler { _ => box.host.scrollTo(40, 0); box.host.scrollTo(80, 10); box.host.focus() } }
      box = tag("section") {}
    }))
    page.click(add) shouldBe true
    val id = page.idOf(box)
    page.commands shouldBe Seq(Seq(id, Protocol.ScrollTop, 80), Seq(id, Protocol.ScrollLeft, 10), Seq(id, Protocol.Focus))
    page.turn(box.host.reveal())
    page.commands shouldBe Seq(Seq(id, Protocol.Reveal))
    page.turn(box.host.selectText())
    page.commands shouldBe Seq(Seq(id, Protocol.SelectText))
  }

  it should "do so with an element that is new as well" in {
    val page               = new PlayedPage
    val isShown            = Property(false)
    var box: ElementComponent = null
    page.open(new Page({ when(isShown) { box = tag("section") { summon[Tag].host.focus() } } }))
    page.turn(isShown.set(true))
    page.commands shouldBe Seq(Seq(page.idOf(box), Protocol.Focus))
  }

  "A scroll" should "tell how far" in {
    val page     = new PlayedPage
    val seen     = mutable.ArrayBuffer.empty[(Double, Double)]
    var box: Tag = null
    page.open(new Page({ box = tag("section") { on("scroll")(event => seen += event.scrollTop -> event.scrollLeft) } }))
    page.scrolls(box, 120.5, 3) shouldBe true
    seen.toSeq shouldBe Seq(120.5 -> 3.0)
  }
}
