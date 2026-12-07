package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.property.{Property, Subscription}
import com.anjunar.scalaee.ui.browser.*
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.{ElementComponent, TextArea, TextComponent}
import com.anjunar.scalaee.ui.ssr.UiServer
import com.anjunar.scalaee.ui.statement.foreach
import org.scalajs.dom
import scala.scalajs.js
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** Test application only. Uses public core contracts, no production bridge or editor dependency.
  *
  * 1.1.7's fixture for its Playwright suite (`npm/browser-tests/test/core.spec.mjs`, unchanged), on the 2.0 kernel:
  * a root is mounted into a render root instead of a cursor, a child below its owner, and 1.x's `KeyedChildren` is the
  * keyed `foreach` over a holder of the sequence.
  */
@JSExportTopLevel("coreFixtures")
object CoreFixtures {
  private class Box(val tagName: String, id: String = "") extends ElementComponent {
    override def compose(): Unit = if (id.nonEmpty) host.setAttribute("id", id)
  }
  private class Label(value: String, id: String = "") extends Box("p", id) {
    val text                     = new TextComponent(value)
    override def compose(): Unit = {
      super.compose()
      Runtime.mount(text, this)
    }
  }
  private class Field(initial: String) extends TextArea(initial) {
    override def compose(): Unit = {
      super.compose()
      host.setAttribute("id", "source")
      host.setAttribute("name", "body")
    }
  }
  private var root: AbstractComponent                = null
  private var moving: Label                          = null
  private var destination: Box                       = null
  private var area: Field                            = null
  private var items: Property[Seq[(String, String)]] = null
  private var lease: Subscription                    = Subscription.empty
  private var hydration: HydratingRoot               = null
  private var ready                                  = 0
  private var repairs                                = 0
  private var captured                               = ""

  private def child[C <: AbstractComponent](owner: AbstractComponent, value: C): C =
    Runtime.mount(value, owner)

  @JSExport def mountMove(container: dom.Element): Unit = {
    root = UiBrowser.render(container)(new Box("div"))
    val source = child(root, new Box("section", "left"))
    destination = child(root, new Box("section", "right"))
    moving = child(source, new Label("A😀BC", "moving"))
    moving.host.setAttribute("contenteditable", "true")
  }
  @JSExport def move(): Unit           = Runtime.move(moving, destination, 0)
  @JSExport def addMovingField(): Unit = { area = child(moving, new Field("control text")) }
  @JSExport def splice(start: Int, count: Int, inserted: String): Unit =
    moving.text.spliceText(start, count, inserted)
  @JSExport def appendMoved(): Unit = { child(moving, new TextComponent("!")); () }
  @JSExport def protect(): Unit     = {
    lease.close(); lease = HostMutationGuard.protect(moving.host)
  }
  @JSExport def release(): Unit                 = lease.close()
  @JSExport def attempt(action: String): String = {
    try {
      action match {
        case "text"     => moving.text.setText("changed")
        case "move"     => move()
        case "remove"   => Runtime.unmount(root)
        case "property" => moving.host.setProperty("textContent", "changed")
        case "mount"    => child(moving, new Label("new"))
      }
      "allowed"
    } catch { case _: HostWriteBlocked => "blocked" }
  }
  @JSExport def dispose(): Unit = { lease.close(); if (root != null && !root.isDisposed) Runtime.unmount(root) }

  @JSExport def mountKeyed(container: dom.Element): Unit = {
    root = UiBrowser.render(container)(new Box("div"))
    items = Property(Seq("a" -> "one", "b" -> "two"))
    DslLayer.renderInto(root) {
      foreach(items, (item: (String, String)) => item._1) { item =>
        val label = child(summon[AbstractComponent], new Label(item.get._2, item.get._1))
        label.own(item.observe(value => label.text.setText(value._2)))
      }
    }
  }
  @JSExport def updateKeyed(): Unit =
    items.set(Seq("b" -> "TWO", "a" -> "one", "c" -> "three"))

  @JSExport def renderArea(value: String): String = UiServer.renderToString() {
    new Box("form") {
      override def compose(): Unit = { child(this, new Field(value)); () }
    }
  }
  @JSExport def hydrateArea(container: dom.Element, initial: String): Unit = {
    hydration = new HydratingRoot(container)
    root = Runtime.mountRoot(new Box("form"), hydration, UiBrowser.environment())
    area = Runtime.mount(new Field(initial), root)
    hydration.completeHydration()
  }
  @JSExport def areaValue(): String                            = area.value
  @JSExport def areaObserved(): String                         = area.valueProperty.get
  @JSExport def areaDefault(): String                          = area.defaultValue
  @JSExport def setAreaValue(value: String): Unit              = area.setValue(value)
  @JSExport def setAreaDefault(value: String): Unit            = area.setDefaultValue(value)
  @JSExport def mountPendingArea(container: dom.Element): Unit = {
    area = new Field("baseline")
    area.setValue("pending draft")
    root = UiBrowser.render(container)(area)
  }

  private def boundaryPage(): AbstractComponent = new Box("main") {
    override def compose(): Unit = {
      area = Runtime.mount(new Field("server"), this)
      val boundary = new HydrationBoundary[String](
        "section",
        _ => { captured = area.value; captured },
        (host, _) => require(!host.attribute("data-reject").contains("yes"), "profile mismatch"),
        _ => repairs += 1
      )({
        for (value <- Seq("first", "second")) {
          val label = new Label(value) {
            override def beforeHostBinding(node: HostNode): Unit =
              if (Rendering.isHydrating(using this))
                require(DomNodes.raw(node).textContent == value, "text mismatch")
          }
          Runtime.mount(label, summon[AbstractComponent])
          Rendering.afterHydration(ready += 1)
        }
      })
      Runtime.mount(boundary, this)
    }
  }
  @JSExport def renderBoundary(): String =
    UiServer.renderToString()(boundaryPage())
  @JSExport def hydrateBoundary(container: dom.Element, complete: Boolean): Unit = {
    ready = 0; repairs = 0; captured = ""
    hydration = new HydratingRoot(container)
    root = Runtime.mountRoot(boundaryPage(), hydration, UiBrowser.environment())
    if (complete) hydration.completeHydration()
  }
  @JSExport def complete(): Unit        = hydration.completeHydration()
  @JSExport def readyCount(): Int       = ready
  @JSExport def repairCount(): Int      = repairs
  @JSExport def capturedValue(): String = captured
}
