package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.html.Button
import com.anjunar.scalaee.ui.html.TextComponent.text
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** What comes from the browser is a stranger's until it is checked (ARCHITECTURE 16.2). */
class RemoteMessageSpec extends AnyFlatSpec with Matchers {

  "A message" should "be read with its fields, its event and the event's details" in {
    val message = RemoteMessage.parse("""[3,2,[5,1,"a",6,4,true],"keydown",["Enter",1],7,2,4,0]""")
    message.number shouldBe 3
    message.applied shouldBe 2
    message.fields.map(field => (field.node, field.edits, field.value)) shouldBe Vector((5, 1, "a"), (6, 4, true))
    message.event shouldBe "keydown"
    message.details shouldBe Vector("Enter", 1.0)
    message.path.map(stop => (stop.node, stop.rule)) shouldBe Vector((7, 2), (4, 0))
    RemoteMessage.parse("[1,0,[]]").event shouldBe null
  }

  it should "be read with what the browser measured" in {
    val message = RemoteMessage.parse("[3,2,[],[[5,120.5,40],[7,1]]]")
    message.reports.map(report => (report.watch, report.values)) shouldBe Vector((5, Vector(120.5, 40.0)), (7, Vector(1.0)))
    message.event shouldBe null
    message.address shouldBe null
  }

  it should "be refused when no player sends it" in {
    Seq(
      "", "[", "null", "{}", "\"x\"", "[]", "[0]", "[1.5]", "[\"1\"]", "[1,0]", "[1,0,[],2]", "[1,0,null]", "[1,0,{}]",
      "[0,0,[]]", "[1,-1,[]]", "[1.5,0,[]]", "[1e30,0,[]]", "[\"1\",0,[]]", "[true,0,[]]",
      "[1,0,[2]]", "[1,0,[2,1]]", "[1,0,[2,0,\"a\"]]", "[1,0,[0,1,\"a\"]]", "[1,0,[2,1,3]]", "[1,0,[2,1,null]]", "[1,0,[2,1,[]]]",
      "[1,0,[],\"click\"]", "[1,0,[],\"click\",[]]", "[1,0,[],\"click\",[],2]", "[1,0,[],\"click\",[],2,0,3]",
      "[1,0,[],\"\",[],2,0]", "[1,0,[],2,[],2,0]", "[1,0,[],\"click\",0,2,0]", "[1,0,[],\"click\",{},2,0]",
      "[1,0,[],\"click\",[null],2,0]", "[1,0,[],\"click\",[true],2,0]", "[1,0,[],\"click\",[[1]],2,0]",
      "[1,0,[],[]]", "[1,0,[],[1]]", "[1,0,[],[[]]]", "[1,0,[],[[1]]]", "[1,0,[],[[0,1]]]", "[1,0,[],[[1.5,1]]]", "[1,0,[],[[1,\"1\"]]]",
      "[1,0,[],[[1,null]]]", "[1,0,[],[[1,1]],2]", "[1,0,[],{}]",
      "[1,0,[],\"click\",[],0,0]", "[1,0,[],\"click\",[],2,-1]", "[1,0,[],\"click\",[],2,\"0\"]"
    ).foreach(text => withClue(text)(a[RemoteProtocolException] should be thrownBy RemoteMessage.parse(text)))
  }

  private final class Counter {
    val page           = new PlayedPage
    val count          = Property(0)
    var button: Button = null
    page.open(new Page({
      text(count.map(_.toString)) {}
      button = Button.button("+") { summon[Button].onClickHandler(_ => count.set(count.get + 1)) }
    }))
    def clicked(number: Int, applied: Int): String =
      s"""[$number,$applied,[],"click",[0,0,1,2],${page.idOf(button)},0]"""
  }

  "A message's number" should "count once, and leave none out" in {
    val counter = new Counter
    import counter.*
    page.receive(clicked(1, 1))
    page.receive(clicked(1, 1))
    count.get shouldBe 1
    a[RemoteProtocolException] should be thrownBy page.receive(clicked(3, 1))
    page.receive(clicked(2, 2))
    count.get shouldBe 2
    page.html should startWith("<main>2")
  }

  it should "not name a batch that was never sent" in {
    val counter = new Counter
    import counter.*
    a[RemoteProtocolException] should be thrownBy page.receive(clicked(1, 2))
    count.get shouldBe 0
    page.receive(clicked(1, 1))
    count.get shouldBe 1
  }

  "A batch" should "be played once, and none left out" in {
    val counter = new Counter
    import counter.*
    page.click(button)
    val html = page.html
    page.player.play(page.batches.last) shouldBe 1
    page.html shouldBe html
    an[IllegalStateException] should be thrownBy page.player.play("[9,1]")
    an[IllegalStateException] should be thrownBy page.player.play("[3,1,[3,99,\"x\"]]")
  }
}
