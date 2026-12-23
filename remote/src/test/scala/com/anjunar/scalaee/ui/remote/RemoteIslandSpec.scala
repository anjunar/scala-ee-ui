package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.forms.IslandInput
import com.anjunar.scalaee.ui.forms.IslandInput.islandInput
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.Island.{give, island}
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.{HeadEntry, Island}
import com.anjunar.scalaee.ui.statement.when
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** What a program in the browser fills, in a page of a server: its properties and its events (ARCHITECTURE 16.8). */
class RemoteIslandSpec extends AnyFlatSpec with Matchers {

  "An island" should "get its properties and tell its events" in {
    val page          = new PlayedPage
    val points        = Property("[1,2]")
    val month         = Property("none")
    var chart: Island = null
    page.open(new Page({
      chart = island("sales-chart", HeadEntry.module("/charts.js"), HeadEntry.styleSheet("/charts.css"), HeadEntry.styleSheet("/more.css")) {
        give("points", points)
        give("columns", 3)
        give("animated", true)
        on("picked") { event =>
          event.key shouldBe ""
          event.button shouldBe -1
          month.set(event.detail)
        }
        on("cleared") { event => month.set(s"cleared${event.detail}") }
      }
      text(month) {}
    }))
    def shown[T](name: String): Option[T] = page.shown(chart).property[T](name)
    shown[String]("points") shouldBe Some("[1,2]")
    shown[Double]("columns") shouldBe Some(3.0)
    shown[Boolean]("animated") shouldBe Some(true)
    page.entries.map(_.key) shouldBe List("module:/charts.js", "stylesheet:/charts.css", "stylesheet:/more.css")

    page.turn(points.set("[3]"))
    page.batches.last shouldBe s"""[2,0,[5,${page.idOf(chart)},"points","[3]"]]"""
    page.happens(chart, "picked", "May")
    page.html should endWith("May</main>")
    page.happens(chart, "cleared")
    page.html should endWith("cleared</main>")
    page.errors shouldBe empty
  }

  it should "have a name that no element of HTML has" in {
    an[IllegalArgumentException] should be thrownBy new Island("chart")
  }

  it should "take its code out of the head when it goes, but not that of another one" in {
    val page  = new PlayedPage
    val first = Property(true)
    page.open(new Page({
      when(first) { island("a-map", HeadEntry.module("/map.js"), HeadEntry.styleSheet("/map.css")) {} }
      island("a-map", HeadEntry.module("/map.js")) {}
    }))
    page.entries.map(_.key).toSet shouldBe Set("module:/map.js", "stylesheet:/map.css")
    page.turn(first.set(false))
    page.entries.map(_.key) shouldBe List("module:/map.js")
  }

  "A key" should "have no detail, and a detail no key" in {
    val page        = new PlayedPage
    var said        = Vector.empty[(String, String)]
    var note: Island = null
    page.open(new Page({ note = island("a-note") { Seq("keydown", "told").foreach(name => on(name)(event => said :+= (event.key, event.detail))) } }))
    page.press(note, "Enter")
    page.happens(note, "told", "Enter")
    said shouldBe Vector(("Enter", ""), ("", "Enter"))
  }

  "An island with a value" should "be a field" in {
    val page              = new PlayedPage
    var note: IslandInput = null
    page.open(new Page({ note = islandInput("a-note", "note", standalone = true) {} }))
    page.turn(note.value.set("Hello"))
    page.shown(note).property[String]("value") shouldBe Some("Hello")
    page.edit(note, "Hello you")
    note.value.get shouldBe "Hello you"
    note.dirtyProperty.get shouldBe true
    page.batches.last should not include "Hello"

    // What the user has not paused after comes with whatever else happens.
    page.edited(note, "Hello all of you")
    page.happens(note, "blur")
    note.value.get shouldBe "Hello all of you"

    page.turn(note.editableProperty.set(false))
    page.shown(note).property[Boolean]("readOnly") shouldBe Some(true)
    page.edit(note, "no")
    note.value.get shouldBe "Hello all of you"
    page.shown(note).property[String]("value") shouldBe Some("Hello all of you")
  }

  /** A text area, and what the browser says of it. */
  private final class Long(longestText: Int = Int.MaxValue) {
    val page           = new PlayedPage(longestText = longestText)
    var area: Tag = null
    page.open(new Page({ area = Tag.tag("textarea") { on("input")(_ => ()) } }))
    def typed(text: String): String = {
      page.edited(area, text)
      val message = page.browser.message(area, "input").nn
      page.receive(message)
      message
    }
    def held: Option[String] = page.browser.mirrorOf(area).property[String]("value")
  }

  "A long text" should "go to the server once, and then what is new in it" in {
    val long = new Long
    import long.*
    val before  = "x" * 2000
    typed(before).length should be > 2000
    held shouldBe Some(before)
    typed(before + "y").length should be < 80
    held shouldBe Some(before + "y")
    typed("a" + before + "y") should include("""[0,2001,"a"]""")
    held shouldBe Some("a" + before + "y")
    typed("x" * 1000) should include("""[0,""")
    held shouldBe Some("x" * 1000)
    // It has become short, and goes as a whole.
    typed("x" * 1000 + "z") should include(s""""${"x" * 1000}z"""")
    held shouldBe Some("x" * 1000 + "z")
    typed("") should include(",\"\"]")
    held shouldBe Some("")
  }

  it should "come together in the middle of a character" in {
    val long = new Long
    import long.*
    val before = "\uD83D\uDE00" * 600
    typed(before)
    val after = "\uD83D\uDE00" * 300 + "\uD83D\uDE01" + "\uD83D\uDE00" * 299
    typed(after)
    held shouldBe Some(after)
  }

  it should "be told from what the page made of it" in {
    val long = new Long
    import long.*
    typed("x" * 2000)
    page.turn(page.browser.mirrorOf(area).setProperty("value", "short"))
    typed("x" * 2000 + "!") should include("[2000,0,\"!\"]")
    held shouldBe Some("x" * 2000 + "!")
  }

  it should "not change by what no player says" in {
    val long = new Long
    import long.*
    typed("x" * 2000)
    val id                                      = page.idOf(area)
    def says(number: Int, value: String): Unit = page.receive(s"[$number,1,[$id,$number,$value]]")
    a[RemoteProtocolException] should be thrownBy says(2, """[1500,501,"a"]""")
    a[RemoteProtocolException] should be thrownBy says(2, """[2147483647,2147483647,"a"]""")
    Seq("[]", "[1,2]", "[-1,0,\"a\"]", "[0,0,1]", "[0.5,0,\"a\"]", "[0,0,\"a\",0]").foreach(value =>
      withClue(value)(a[RemoteProtocolException] should be thrownBy says(2, value))
    )
    held shouldBe Some("x" * 2000)
    says(2, """[1,1,"a"]""")
    held shouldBe Some("xax")
    // That is short: there is nothing any more that could change.
    a[RemoteProtocolException] should be thrownBy says(3, """[1,1,"b"]""")
    // An element that is not there any more, or never was.
    page.receive(s"[3,1,[999,1,[1,1,\"b\"]]]")
    held shouldBe Some("xax")
  }

  it should "not grow without an end" in {
    val long = new Long(longestText = 3000)
    import long.*
    typed("x" * 2000)
    typed("x" * 2000 + "y" * 1000)
    intercept[RemoteProtocolException](typed("x" * 2000 + "y" * 1001)).isTooLarge shouldBe true
  }

  it should "leave the page room for no more of them than the limit altogether" in {
    val page             = new PlayedPage(longestText = 5000)
    val isThere          = Property(true)
    var (one, two)       = (null: Tag, null: Tag)
    page.open(new Page({
      one = Tag.tag("textarea") { on("input")(_ => ()) }
      when(isThere) { two = Tag.tag("textarea") { on("input")(_ => ()) } }
    }))
    def typed(area: Tag, text: String): Unit = { page.edited(area, text); page.receive(page.browser.message(area, "input").nn) }
    typed(two, "b" * 2000)
    typed(one, "a" * 3000)
    typed(one, "c" * 2900)
    page.turn(isThere.set(false))
    typed(one, "a" * 5000)
    a[RemoteProtocolException] should be thrownBy typed(one, "a" * 5001)
  }

  it should "be told of once in a message" in {
    a[RemoteProtocolException] should be thrownBy RemoteMessage.parse("""[1,0,[3,1,"x",3,2,"y"]]""")
    RemoteMessage.parse("""[1,0,[3,1,"x",4,2,"y"]]""").fields.length shouldBe 2
  }
}
