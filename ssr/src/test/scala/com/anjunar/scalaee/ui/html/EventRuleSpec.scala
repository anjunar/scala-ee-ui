package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.browser.testkit.{TestElement, TestRender, TestRoot, UiSuite}
import com.anjunar.scalaee.ui.browser.{EventRule, Keys, PrimaryClick, UiEvent}
import com.anjunar.scalaee.ui.component.{Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.{declare, on}
import com.anjunar.scalaee.ui.testkit.ManualDispatcher
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.concurrent.duration.*
import scala.scalajs.js

/** What a listener says about its events (ARCHITECTURE 16.3), with events that say of themselves what happened. How a
  * browser's own events read is at the end, on Node.js, and in `events.spec.mjs` of the Playwright suite.
  */
class EventRuleSpec extends AnyFlatSpec with Matchers with UiSuite {

  /** An event below `inside` that a suite makes up, and what was done to it. */
  private class Happened(
      override val key: String = "",
      override val button: Int = -1,
      modifiers: String = "",
      override val isPrevented: Boolean = false,
      composing: Boolean = false,
      repeated: Boolean = false,
      inside: String = ""
  ) extends UiEvent {
    val raw: Any                = null
    val done                    = mutable.ArrayBuffer.empty[String]
    def preventDefault(): Unit  = done += "prevented"
    def stopPropagation(): Unit = done += "stopped"

    override def shift: Boolean                                  = modifiers.contains("shift")
    override def ctrl: Boolean                                   = modifiers.contains("ctrl")
    override def alt: Boolean                                    = modifiers.contains("alt")
    override def meta: Boolean                                   = modifiers.contains("meta")
    override private[ui] def isComposing: Boolean                = composing
    override private[ui] def isRepeated: Boolean                 = repeated
    override private[ui] def isOnListener: Boolean               = inside.isEmpty
    override private[ui] def isInside(selector: String): Boolean = inside.nonEmpty && selector.split(", ").contains(inside)
  }

  /** What a listener at `host` under the rule does with the event: `heard` when its handler gets it. */
  private def under(rule: EventRule, event: Happened, host: TestElement = new TestElement("div")): Seq[String] = {
    rule.at(host)(event)(_ => event.done += "heard")
    event.done.toSeq
  }

  private val nothing = Seq.empty[String]
  private val heard   = Seq("heard")

  "A rule" should "let everything through, or nothing" in {
    under(EventRule.any, new Happened("a", modifiers = "ctrl", isPrevented = true)) shouldBe heard
    under(EventRule.never, new Happened("a")) shouldBe nothing
    under(EventRule.never.prevent.stop, new Happened("a")) shouldBe nothing
  }

  it should "act on what it lets through before the handler has it" in {
    under(EventRule.prevent, new Happened) shouldBe Seq("prevented", "heard")
    under(EventRule.stop, new Happened) shouldBe Seq("stopped", "heard")
    under(Keys("Enter").prevent.stop, new Happened("Enter")) shouldBe Seq("prevented", "stopped", "heard")
    under(Keys("Enter").prevent.stop, new Happened("Escape")) shouldBe nothing
  }

  it should "want some keys only" in {
    val keys = Keys("ArrowUp", "ArrowDown")
    Seq("ArrowUp", "ArrowDown", "Up", "").map(key => under(keys, new Happened(key))) shouldBe Seq(heard, heard, nothing, nothing)
    under(keys, new Happened("ArrowUp", modifiers = "ctrl")) shouldBe heard
  }

  "A plain key" should "be nobody else's: no shortcut, no input method's, not prevented further inside" in {
    val plain = Keys("a").plain
    under(plain, new Happened("a")) shouldBe heard
    under(plain, new Happened("a", modifiers = "shift")) shouldBe heard
    Seq("ctrl", "alt", "meta").foreach(modifier => under(plain, new Happened("a", modifiers = modifier)) shouldBe nothing)
    under(plain, new Happened("a", composing = true)) shouldBe nothing
    under(plain, new Happened("a", isPrevented = true)) shouldBe nothing
  }

  "A primary click" should "be one with the main button and without a modifier" in {
    under(PrimaryClick, new Happened(button = 0)) shouldBe heard
    under(PrimaryClick, new Happened) shouldBe heard // one that a script made
    under(PrimaryClick, new Happened(button = 1)) shouldBe nothing
    Seq("shift", "ctrl", "alt", "meta").foreach(modifier =>
      under(PrimaryClick, new Happened(button = 0, modifiers = modifier)) shouldBe nothing
    )
    under(PrimaryClick, new Happened(button = 0, isPrevented = true)) shouldBe nothing
  }

  "A rule about the place" should "leave alone what is inside others" in {
    val rule = EventRule.any.ignoreInside(EventRule.Fields)
    under(rule, new Happened) shouldBe heard
    under(rule, new Happened(inside = "span")) shouldBe heard
    under(rule, new Happened(inside = "textarea")) shouldBe nothing
    under(rule, new Happened(inside = "[role=grid]")) shouldBe heard
    under(EventRule.any.ignoreInside(EventRule.Widgets), new Happened(inside = "[role=grid]")) shouldBe nothing
    under(rule.ignoreInside(".own"), new Happened(inside = ".own")) shouldBe nothing
    under(rule.ignoreInside(".own"), new Happened(inside = "textarea")) shouldBe nothing
    under(EventRule.any.onlySelf, new Happened) shouldBe heard
    under(EventRule.any.onlySelf, new Happened(inside = "span")) shouldBe nothing
  }

  it should "know a link of the application" in {
    def link(attributes: (String, String)*) = {
      val element = new TestElement("a")
      attributes.foreach(element.setAttribute)
      under(EventRule.any.onAppLink, new Happened, element)
    }
    link("href" -> "/customers") shouldBe heard
    link("href" -> "/customers", "target" -> "") shouldBe heard
    link("href" -> "/customers", "target" -> "_blank") shouldBe nothing
    link("href" -> "https://example.com/") shouldBe nothing
    link() shouldBe nothing
  }

  "A held key" should "count once" in {
    under(Keys("Enter").noRepeat, new Happened("Enter")) shouldBe heard
    under(Keys("Enter").noRepeat, new Happened("Enter", repeated = true)) shouldBe nothing
    under(Keys("Enter"), new Happened("Enter", repeated = true)) shouldBe heard
  }

  "Rules" should "be values" in {
    Keys("a", "b").plain.prevent shouldBe Keys("a", "b").prevent.plain
    Keys("a", "b").hashCode shouldBe Keys("a", "b").hashCode
    Keys("a", "b") should not be Keys("b", "a")
    EventRule.any.ignoreInside("p") should not be EventRule.any
    EventRule.prevent.prevent should be theSameInstanceAs EventRule.prevent
    Keys("a").plain.prevent.ignoreInside("p").toString shouldBe "Keys(a).plain.prevent.ignoreInside(p)"
    PrimaryClick.toString shouldBe "PrimaryClick"
    EventRule.any.throttle(1.second).debounce(2.millis) shouldBe EventRule.any.debounce(2.millis)
    EventRule.any.debounce(1.milli) should not be EventRule.any.debounce(2.millis)
    EventRule.any.debounce(2.millis).prevent.toString shouldBe "any.debounce(2 ms).prevent"
    PrimaryClick.oneAtATime.toString shouldBe "PrimaryClick.oneAtATime"
    an[IllegalArgumentException] should be thrownBy EventRule.any.debounce((-1).milli)
  }

  private final class Page(body: ElementComponent ?=> Unit) extends ElementComponent {
    val tagName: String          = "main"
    override def compose(): Unit = DslLayer.render(this)(body(using this))
  }

  private def mount(body: ElementComponent ?=> Unit): (TestElement, Page) = {
    val root = new TestRoot()
    val page = TestRender.mount(new Page(body), root)
    (root.element.elements.head, page)
  }

  "A listener" should "follow a rule that changes with the page" in {
    val open      = Property(false)
    val log       = mutable.ArrayBuffer.empty[String]
    val (main, _) = mount {
      on("click", open.map(if (_) EventRule.prevent else EventRule.never))(_ => log += "click")
    }
    main.fireClick() shouldBe false
    log shouldBe empty
    open.set(true)
    main.fireClick() shouldBe true
    log.toSeq shouldBe Seq("click")
  }

  it should "need no handler where the rule says it all" in {
    val (main, _) = mount { declare("submit", EventRule.prevent) }
    main.fire("submit") shouldBe true
  }

  it should "end with its component" in {
    val (main, page) = mount { on("click", EventRule.prevent)(_ => fail("The page is gone.")) }
    page.dispose()
    main.hasListener("click") shouldBe false
  }

  /** A page whose clock the suite moves. An event's `raw` is its name here. */
  private final class Paced(rule: EventRule | ReadOnlyProperty[EventRule], failing: String = "") {
    val clock  = new ManualDispatcher
    val heard  = mutable.ArrayBuffer.empty[String]
    val failed = mutable.ArrayBuffer.empty[String]
    val root   = new TestRoot()
    val page   = Runtime.mountRoot(
      new Page({
        on("input", rule) { event =>
          heard += event.raw.toString
          if (event.raw == failing) throw new IllegalStateException("expected")
        }
      }),
      root,
      new UiEnvironment(clock, (error, where) => failed += s"$where: ${error.getMessage}")
    )
    def after(millis: Int, happens: String = ""): Seq[String] = {
      val _ = clock.advance(millis.millis)
      if (happens.nonEmpty) { val _ = root.element.elements.head.fire("input", happens) }
      heard.toSeq
    }
  }

  "A debounced listener" should "hear the last of a run, as it was when it happened" in {
    val page = new Paced(EventRule.any.debounce(100.millis))
    page.after(0, "a") shouldBe nothing
    page.after(99, "ab") shouldBe nothing
    page.after(99, "abc") shouldBe nothing
    page.after(99) shouldBe nothing
    page.after(1) shouldBe Seq("abc")
    page.after(500) shouldBe Seq("abc")
    page.after(0, "d") shouldBe Seq("abc")
    page.page.dispose()
    page.after(500) shouldBe Seq("abc")
  }

  "A throttled listener" should "hear the first at once, one in each interval, and the last" in {
    val page = new Paced(EventRule.any.throttle(100.millis))
    page.after(0, "a") shouldBe Seq("a")
    page.after(30, "b") shouldBe Seq("a")
    page.after(30, "c") shouldBe Seq("a")
    page.after(40) shouldBe Seq("a", "c")
    page.after(50, "d") shouldBe Seq("a", "c")
    page.after(50) shouldBe Seq("a", "c", "d")
    page.after(500) shouldBe Seq("a", "c", "d")
    page.after(0, "e") shouldBe Seq("a", "c", "d", "e")
  }

  it should "go on after one that failed later, which the page hears of" in {
    val page = new Paced(EventRule.any.throttle(100.millis), failing = "b")
    page.after(0, "a")
    page.after(1, "b")
    page.after(100, "c") shouldBe Seq("a", "b")
    page.failed.toSeq shouldBe Seq("on input: expected")
    page.after(100) shouldBe Seq("a", "b", "c")
  }

  "A pace" should "change with the page" in {
    val busy = Property(true)
    val page = new Paced(busy.map(if (_) EventRule.any.debounce(100.millis) else EventRule.any))
    page.after(0, "a") shouldBe nothing
    busy.set(false)
    page.after(0, "b") shouldBe Seq("a", "b")
    page.after(500) shouldBe Seq("a", "b")
  }

  "A browser's event" should "read as what happened, wherever it is read" in {
    onJavaScriptOnly()
    val event = read(js.Dynamic.literal(key = "Enter", shiftKey = true, metaKey = true, button = 2, clientX = 1.5, clientY = 4,
      defaultPrevented = true, isComposing = true, repeat = true, currentTarget = js.Dynamic.literal(value = "text", checked = true)))
    (event.key, event.shift, event.ctrl, event.alt, event.meta) shouldBe ("Enter", true, false, false, true)
    (event.button, event.x, event.y, event.value, event.checked) shouldBe (2, 1.5, 4.0, "text", true)
    (event.isPrevented, event.isComposing, event.isRepeated, event.isOnListener) shouldBe (true, true, true, true)
  }

  it should "read as nothing where it says nothing" in {
    val event = read(null)
    (event.key, event.shift, event.ctrl, event.alt, event.meta) shouldBe ("", false, false, false, false)
    (event.button, event.x, event.y, event.value, event.checked) shouldBe (-1, 0.0, 0.0, "", false)
    (event.isPrevented, event.isComposing, event.isRepeated, event.isOnListener) shouldBe (false, false, false, true)
    event.isInside("input") shouldBe false
  }

  private def read(native: Any): UiEvent = new UiEvent {
    def raw: Any                = native
    def preventDefault(): Unit  = ()
    def stopPropagation(): Unit = ()
  }
}
