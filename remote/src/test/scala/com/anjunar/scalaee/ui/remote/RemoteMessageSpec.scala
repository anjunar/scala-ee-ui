package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.html.Button
import com.anjunar.scalaee.ui.html.TextComponent.text
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** What comes from the browser is a stranger's until it is checked (ARCHITECTURE 16.2). */
class RemoteMessageSpec extends AnyFlatSpec with Matchers {

  "A message" should "be read with its fields, its event and the event's details" in {
    val message = RemoteMessage.parse("""[3,2,[5,1,"a",6,4,true],7,"keydown","Enter",1,null]""")
    message.number shouldBe 3
    message.applied shouldBe 2
    message.fields.map(field => (field.node, field.edits, field.value)) shouldBe Vector((5, 1, "a"), (6, 4, true))
    message.node shouldBe 7
    message.event shouldBe "keydown"
    message.details shouldBe Vector("Enter", 1.0, null)
    RemoteMessage.parse("[1,0,[]]").event shouldBe null
  }

  it should "be refused when no player sends it" in {
    Seq(
      "", "[", "null", "{}", "\"x\"", "[]", "[1]", "[1,0]", "[1,0,[],2]", "[1,0,null]", "[1,0,{}]",
      "[0,0,[]]", "[1,-1,[]]", "[1.5,0,[]]", "[1e30,0,[]]", "[\"1\",0,[]]", "[true,0,[]]",
      "[1,0,[2]]", "[1,0,[2,1]]", "[1,0,[2,0,\"a\"]]", "[1,0,[0,1,\"a\"]]", "[1,0,[2,1,3]]", "[1,0,[2,1,null]]", "[1,0,[2,1,[]]]",
      "[1,0,[],0,\"click\"]", "[1,0,[],2,3]", "[1,0,[],2,\"\"]", "[1,0,[],2,\"click\",{}]", "[1,0,[],2,\"click\",[1]]"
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
    val id: Int = page.idOf(button)
  }

  "A message's number" should "count once, and leave none out" in {
    val counter = new Counter
    import counter.*
    page.receive(s"""[1,1,[],$id,"click"]""")
    page.receive(s"""[1,1,[],$id,"click"]""")
    count.get shouldBe 1
    a[RemoteProtocolException] should be thrownBy page.receive(s"""[3,1,[],$id,"click"]""")
    page.receive(s"""[2,2,[],$id,"click"]""")
    count.get shouldBe 2
    page.html should startWith("<main>2")
  }

  it should "not name a batch that was never sent" in {
    val counter = new Counter
    import counter.*
    a[RemoteProtocolException] should be thrownBy page.receive(s"""[1,2,[],$id,"click"]""")
    count.get shouldBe 0
    page.receive(s"""[1,1,[],$id,"click"]""")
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
