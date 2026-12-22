package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.property.{Equality, Property}
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.browser.{HostMutationGuard, HostWriteBlocked, HydrationBoundary}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.{ElementComponent, TextArea, TextComponent}
import com.anjunar.scalaee.ui.statement.{foreach, KeyedChildren}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class HostEditingSpec extends AnyFlatSpec with UiSuite with Matchers {
  private class Box(val tagName: String = "div") extends ElementComponent
  private class Label(value: String, val key: String = "") extends Box("p") {
    val text                     = new TextComponent(value)
    override def compose(): Unit = Runtime.mount(text, this)
  }

  // 1.x's `KeyedChildren(values, key, create, update)` is the core's keyed `foreach` (6.7): a remaining key gets its new
  // value through the holder, which `update` follows. The holder notifies every set, as 1.x's `setItems` reconciled.
  private final class Keyed[V](val items: Property[Seq[V]], val group: KeyedChildren[V, String]) {
    def setItems(values: Seq[V]): Unit           = items.set(values)
    def labels: Seq[Label]                       = group.children.map(_.children.head.asInstanceOf[Label])
    def componentFor(key: String): Option[Label] = labels.find(_.key == key)
  }
  private def keyed[V](parent: AbstractComponent, values: Seq[V], key: V => String)(create: V => Label)(
      update: (Label, V) => Unit
  ): Keyed[V] = {
    val items                           = Property[Seq[V]](values, Equality.never)
    var group: KeyedChildren[V, String] = null
    DslLayer.renderInto(parent) {
      group = foreach(items, key) { item =>
        val label = DslLayer.child(create(item.get)) {}
        AbstractComponent.own(item.observe(value => update(label, value)))
      }
    }
    new Keyed(items, group)
  }
  private def child[C <: AbstractComponent](parent: AbstractComponent, component: C): C =
    Runtime.mount(component, parent)
  private def fixture(): (SsrRoot, Box) = {
    val cursor = new SsrRoot()
    (cursor, Ssr.mountRoot(new Box(), cursor))
  }

  "Text splices" should "use UTF-16 offsets and retain the same host" in {
    val (cursor, root) = fixture()
    val text           = child(root, new TextComponent("A😀B"))
    val original       = text.firstPhysicalHost.get
    text.spliceText(1, 2, "e\u0301")
    text.getText shouldBe "Ae\u0301B"
    text.firstPhysicalHost.get should be theSameInstanceAs original
    cursor.collectHtml() shouldBe "<div>Ae\u0301B</div>"
  }

  it should "reject invalid ranges without changing mounted or pending text" in {
    val text = new TextComponent("abc")
    intercept[IllegalArgumentException](text.spliceText(2, Int.MaxValue, "x"))
    text.getText shouldBe "abc"
    val (_, root) = fixture()
    child(root, text)
    intercept[IllegalArgumentException](text.spliceText(-1, 1, "x"))
    text.getText shouldBe "abc"
  }

  "SSR insertion" should "move existing references instead of duplicating them" in {
    val parent = new SsrHostElement("p")
    val a      = new SsrTextNode("a")
    val b      = new SsrTextNode("b")
    parent.insertBefore(a, None)
    parent.insertBefore(b, None)
    parent.insertBefore(b, Some(a))
    // "b" and "a" are two adjacent non-empty text nodes -- SsrTextNode.Boundary keeps the parser
    // from merging them back into one Text node ("ba") during hydration.
    parent.renderHtml() shouldBe "<p>b<!--ui:text-boundary-->a</p>"
    parent.childCount shouldBe 2
    val other = new SsrHostElement("p")
    other.insertBefore(b, None)
    parent.renderHtml() shouldBe "<p>a</p>"
    other.renderHtml() shouldBe "<p>b</p>"
  }

  it should "validate cycles and anchors before removing the source" in {
    val parent = new SsrHostElement("div")
    val nested = new SsrHostElement("p")
    parent.insertBefore(nested, None)
    intercept[IllegalArgumentException](nested.insertBefore(parent, None))
    intercept[IllegalArgumentException](parent.insertBefore(nested, Some(new SsrTextNode("x"))))
    parent.renderHtml() shouldBe "<div><p></p></div>"
  }

  "SSR removal" should "re-hint the siblings it shifts so hints stay lower bounds" in {
    val parent = new SsrHostElement("ul")
    val nodes  = (0 until 6).map(index => new SsrHostElement("li"))
    nodes.foreach(parent.insertBefore(_, None))

    parent.removeChild(nodes(1))

    // A hint pointing past its node would make SsrNode.indexIn scan forward in vain and fall back
    // to a full search; see the comment there.
    nodes.drop(2).zipWithIndex.foreach { case (node, offset) =>
      SsrNode.hintOf(node) shouldBe 1 + offset
    }
    SsrNode.hintOf(nodes(1)) shouldBe -1

    parent.insertBefore(nodes(1), Some(nodes(5)))
    parent.renderHtml() shouldBe "<ul>" + "<li></li>" * 6 + "</ul>"
    SsrNode.hintOf(nodes(1)) shouldBe 4
    SsrNode.hintOf(nodes(5)) shouldBe 5
  }

  "SSR properties" should "reflect only properties that have a content attribute" in {
    val select = new SsrHostElement("select")
    select.setProperty("selectedIndex", 2)
    select.setProperty("value", "x")
    select.setProperty("readOnly", true)
    select.setProperty("textContent", "ignored")

    // Still readable as properties, just not serialized.
    select.property[Int]("selectedIndex") shouldBe Some(2)
    select.property[String]("textContent") shouldBe Some("ignored")
    select.renderHtml() shouldBe "<select value=\"x\" readonly=\"readonly\"></select>"

    select.setProperty("readOnly", false)
    select.setProperty("value", null)
    select.renderHtml() shouldBe "<select></select>"
  }

  "Runtime.move" should "preserve physical children and later updates across parents" in {
    val (cursor, root) = fixture()
    val left           = child(root, new Box("section"))
    val right          = child(root, new Box("article"))
    val a              = child(left, new Label("a"))
    val b              = child(right, new Label("b"))
    val original       = a.host
    Runtime.move(a, right, 0)
    a.host should be theSameInstanceAs original
    a.parent shouldBe Some(right)
    left.children shouldBe empty
    right.children shouldBe Seq(a, b)
    a.text.setText("updated")
    child(a, new TextComponent("!"))
    // "updated" and "!" are two adjacent non-empty text nodes -- see SsrTextNode.Boundary.
    cursor.collectHtml() shouldBe "<div><section></section><article><p>updated<!--ui:text-boundary-->!</p><p>b</p></article></div>"
    Runtime.move(a, right, 1)
    right.children shouldBe Seq(b, a)
    Runtime.unmount(a)
    right.children shouldBe Seq(b)
    a.isDisposed shouldBe true
  }

  it should "reject context changes, cycles, virtual roots and invalid positions" in {
    val (_, root) = fixture()
    val left      = child(root, new Box())
    val right     = child(root, new Box())
    val service   = Context.create[String]("service")
    service.provide("left")(using left)
    service.provide("right")(using right)
    val label = child(left, new Label("a"))
    intercept[IllegalArgumentException](Runtime.move(label, right, 0))
    intercept[IllegalArgumentException](Runtime.move(left, label, 0))
    intercept[IllegalArgumentException](Runtime.move(label, left, 2))
    // 1.x refused to move a virtual root (its cursor could not); the core moves a virtual component with its run of
    // nodes (6.3), as `foreach` does with its rows, so that check is not carried over.
    val group = keyed(left, Seq.empty[String], identity)(new Label(_))((c, value) => c.text.setText(value)).group
    label.parent shouldBe Some(left)
    left.children shouldBe Seq(label, group)
  }

  "KeyedChildren" should "update values and reorder without recreating components" in {
    val (cursor, root) = fixture()
    var created        = 0
    val items          = keyed(root, Seq("a" -> "one", "b" -> "two"), _._1) { item =>
      created += 1; new Label(item._2, item._1)
    }((c, item) => c.text.setText(item._2))
    val a = items.componentFor("a").get
    val b = items.componentFor("b").get
    items.setItems(Seq("b" -> "TWO", "a" -> "one", "c" -> "three"))
    items.labels.take(2) shouldBe Seq(b, a)
    items.componentFor("a").get should be theSameInstanceAs a
    b.text.getText shouldBe "TWO"
    created shouldBe 3
    items.setItems(Seq("b" -> "TWO"))
    a.isDisposed shouldBe true
    cursor.collectHtml() should include("<p>TWO</p>")
    intercept[IllegalArgumentException](items.setItems(Seq("b" -> "x", "b" -> "y")))
    b.text.getText shouldBe "TWO"
  }

  "Runtime.move context checks" should "reject equal but distinct service instances" in {
    final case class Service(value: String)
    val (_, root) = fixture()
    val left      = child(root, new Box())
    val right     = child(root, new Box())
    val context   = Context.create[Service]("reference service")
    context.provide(Service("equal"))(using left)
    context.provide(Service("equal"))(using right)
    val label = child(left, new Label("a"))
    intercept[IllegalArgumentException](Runtime.move(label, right, 0))
    label.parent shouldBe Some(left)
  }

  // 1.x's `KeyedChildren.transferTo` handed a key's component to another group. The core's keyed `foreach` has no
  // counterpart, and none is built: no module of 1.1.7 called it, the controls neither (plan, F29). Its test
  // "transfer keys across groups and keep subsequent updates in the destination" is not carried over.

  "Mutation guards" should "reject writes, ancestor removal and moves before ownership changes" in {
    val (cursor, root) = fixture()
    val label          = child(root, new Label("a"))
    val target         = child(root, new Box())
    val lease          = HostMutationGuard.protect(label.host)
    try {
      val before = cursor.collectHtml()
      intercept[HostWriteBlocked](label.text.setText("b"))
      intercept[HostWriteBlocked](label.text.spliceText(0, 1, "b"))
      intercept[HostWriteBlocked](Runtime.move(label, target, 0))
      intercept[HostWriteBlocked](Runtime.unmount(root))
      intercept[HostWriteBlocked](root.dispose())
      intercept[HostWriteBlocked](label.setClasses(Seq("blocked")))
      label.getClasses shouldBe empty
      val pending = new Label("new")
      intercept[HostWriteBlocked](child(label, pending))
      pending.isBound shouldBe false
      pending.parent shouldBe None
      root.isDisposed shouldBe false
      label.text.getText shouldBe "a"
      label.parent shouldBe Some(root)
      cursor.collectHtml() shouldBe before
      label.text.setText("a") // no-op needs no write
    } finally lease.close()
    lease.close()
    label.text.setText("b")
    Runtime.unmount(root)
    root.isDisposed shouldBe true
  }

  it should "preflight an entire keyed update and allow a retry after release" in {
    val (_, root) = fixture()
    val items     = keyed(root, Seq("a", "b"), identity)(value => new Label(value, value))((c, value) =>
      c.text.setText(value)
    )
    val a     = items.componentFor("a").get
    val lease = HostMutationGuard.protect(a.host)
    try {
      intercept[HostWriteBlocked](items.setItems(Seq("b")))
      items.group.children.size shouldBe 2
      a.isDisposed shouldBe false
    } finally lease.close()
    items.setItems(Seq("b"))
    a.isDisposed shouldBe true
  }

  "Textarea SSR" should "emit safe RCDATA without comment anchors and preserve a leading LF" in {
    for (
      (value, expected) <- Seq(
        ""             -> "",
        "\nabc"        -> "\n\nabc",
        "&</textarea>" -> "&amp;&lt;/textarea&gt;"
      )
    ) {
      val html = Ssr.render(new TextArea(value))
      html shouldBe s"<textarea>$expected</textarea>"
    }
  }

  it should "separate current value and reset baseline and normalize line endings" in {
    val (cursor, root) = fixture()
    val field          = child(root, new TextArea("a\r\nb"))
    field.setValue("draft")
    field.setDefaultValue("reset")
    field.value shouldBe "draft"
    field.defaultValue shouldBe "reset"
    field.reset()
    field.value shouldBe "reset"
    field.valueProperty.get shouldBe "reset"
    cursor.collectHtml() should include("<textarea>reset</textarea>")
  }

  "HydrationBoundary SSR" should "render normally without browser capture or recovery" in {
    val html = Ssr.render(
      new HydrationBoundary[Unit](
        "section",
        _ => fail("capture on server"),
        (_, _) => fail("preflight on server")
      )({
        Runtime.mount(new Label("hello"), summon[AbstractComponent])
      })
    )
    html shouldBe "<section><p>hello</p></section>"
  }

  "Textarea pending state" should "retain a value set before mounting and its independent baseline" in {
    val (_, root) = fixture()
    val field     = new TextArea("baseline")
    field.setValue("draft")
    child(root, field)
    field.value shouldBe "draft"
    field.defaultValue shouldBe "baseline"
  }
}
