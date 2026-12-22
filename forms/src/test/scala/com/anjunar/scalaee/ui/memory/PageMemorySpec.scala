package com.anjunar.scalaee.ui.memory

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.testkit.ManualDispatcher
import com.anjunar.scalaee.ui.testkit.headless.{Box, RecordingErrors, Screen}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.util.UUID

enum Tab derives Remembered { case Contacts, Invoices, Notes }

final case class Zoom(percent: Int)

/** What a page has for the page that follows (12.9), without a browser and without forms. */
class PageMemorySpec extends AnyFlatSpec with Matchers {

  private def page(memory: PageMemory | Null)(body: AbstractComponent ?=> Unit): Box =
    DslLayer.root(new Box, new Screen, new UiEnvironment(new ManualDispatcher, new RecordingErrors)) {
      val root = summon[Box]
      if (memory != null) PageMemory.context.provide(memory)(using root)
      DslLayer.child(new Box)(body(using summon[Box]))
    }

  "A remembered value" should "begin with what it had, and without a memory be a property" in {
    val first                 = new PageMemory
    var tab: Property[Tab]    = null
    val before                = page(first) { tab = remembered("tab", Tab.Contacts) }
    tab.get shouldBe Tab.Contacts
    first.state shouldBe empty // what it begins with needs no place
    tab.set(Tab.Notes)
    first.state shouldBe Seq("tab" -> "Notes")
    val state = first.state
    Runtime.unmount(before)
    first.state shouldBe empty

    val second = new PageMemory(state)
    second.unclaimed shouldBe Seq("tab")
    val after = page(second) { tab = remembered("tab", Tab.Contacts) }
    tab.get shouldBe Tab.Notes
    second.unclaimed shouldBe empty
    second.state shouldBe state
    Runtime.unmount(after)

    val alone = page(null) { tab = remembered("tab", Tab.Invoices) }
    tab.get shouldBe Tab.Invoices
    Runtime.unmount(alone)
  }

  it should "begin anew where the text names no value any more" in {
    var tab: Property[Tab] = null
    val memory             = new PageMemory(Seq("tab" -> "Offers"))
    val root               = page(memory) { tab = remembered("tab", Tab.Contacts) }
    tab.get shouldBe Tab.Contacts
    memory.state shouldBe empty
    Runtime.unmount(root)
  }

  it should "count the components that share a name, in their order" in {
    var all    = List.empty[Property[Int]]
    val first  = new PageMemory
    val before = page(first) { all = List.fill(3)(remembered("count", 0)) }
    all(0).set(1)
    all(2).set(3)
    val state = first.state
    state.map(_._2) shouldBe Seq("1", "3")
    Runtime.unmount(before)
    val after = page(new PageMemory(state)) { all = List.fill(3)(remembered("count", 0)) }
    all.map(_.get) shouldBe List(1, 0, 3)
    Runtime.unmount(after)
  }

  it should "wait for a component that is not there yet, across several pages, until the user goes elsewhere" in {
    val isOpen               = Property(false)
    var text: Property[String] = null
    val memory               = new PageMemory(Seq("note" -> "half"))
    val root                 = page(memory) { when(isOpen) { text = remembered("note", "") } }
    memory.state shouldBe Seq("note" -> "half")
    isOpen.set(true)
    text.get shouldBe "half"
    text.set("whole")
    memory.state shouldBe Seq("note" -> "whole")
    isOpen.set(false)
    memory.state shouldBe empty
    Runtime.unmount(root)

    val other = new PageMemory(Seq("note" -> "half"))
    other.forget()
    other.state shouldBe empty
  }

  "Remembered" should "read what it has written" in {
    def check[T](values: T*)(using written: Remembered[T]): Unit = values.foreach(value => written.read(written.write(value)) shouldBe Some(value))
    check("", "a\nb: c", "🦊")
    check(true, false)
    check(0, -7, Int.MaxValue)
    check(Long.MinValue)
    check(0.1, -1e300)
    check(BigDecimal("1234567890.123456789"))
    check(UUID.fromString("0b7a6c1e-6a5e-4b0e-9f43-0d6a1d8a9f00"))
    check(Tab.values*)
    check[Option[String]](None, Some(""), Some("a"))
    check[Seq[String]](Nil, Seq(""), Seq("1:2", "", "🦊"))
    check[Set[Tab]](Set.empty, Set(Tab.Notes, Tab.Contacts))
    given Remembered[Zoom] = Remembered.of[Zoom](_.percent.toString)(_.toIntOption.map(Zoom(_)))
    check(Zoom(80))
    check[Option[Seq[Zoom]]](Some(Seq(Zoom(1), Zoom(2))))
  }

  it should "make nothing of what it has not written" in {
    summon[Remembered[Int]].read("x") shouldBe None
    summon[Remembered[UUID]].read("x") shouldBe None
    summon[Remembered[BigDecimal]].read("") shouldBe None
    summon[Remembered[Seq[String]]].read("5:ab") shouldBe None
    summon[Remembered[Seq[String]]].read("ab") shouldBe None
    // A case that is gone leaves the others.
    summon[Remembered[Seq[Tab]]].read("6:Offers5:Notes") shouldBe Some(Seq(Tab.Notes))
  }
}
