package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

/** An element that a program in the browser fills: an editor, a map, a chart (ARCHITECTURE 16.8). In HTML it is a custom
  * element, of this library's `IslandElement` or of anybody's.
  *
  * {{{
  * island("sales-chart", HeadEntry.module("/charts.js")) {
  *   give("points", points.map(_.asJson))
  *   on("picked") { event => month.set(event.detail) }
  * }
  * }}}
  *
  * The page knows its properties and its events and nothing of what is in it, so that it is the same in a page of the
  * browser's own and in one that runs on a server. A property is a text, a number or a boolean, and a text may be JSON.
  *
  * One that has a `value` and tells `input` when the user has changed it is a field: a page on a server has its value with
  * everything the user does next, `disabled` and `readOnly` are heeded there, and it goes over to a page that is built
  * again.
  *
  * @param code
  *   what the browser needs for it, `HeadEntry.module` and `HeadEntry.styleSheet`: in the document's head for as long as the
  *   island is there. That takes a `DocumentHead`, which every page on a server has.
  */
class Island(val tagName: String, code: Seq[HeadEntry] = Nil) extends ElementComponent {
  require(tagName.indexOf('-') > 0, s"The name of an island has a hyphen, as every custom element's; '$tagName' has none.")

  override def compose(): Unit = {
    if (code.nonEmpty) DocumentHead.current(using this).foreach(_.bind(code*)(using this))
    // Its program may have been faster than the page's: what is in it by now is not the page's.
    if (Rendering.isHydrating(using this)) _stream.nn.takeRest()
  }
}

object Island {
  def island(tagName: String, code: HeadEntry*)(body: Island ?=> Unit)(using AbstractComponent): Island =
    DslLayer.child(new Island(tagName, code)) { body }

  /** Gives the island a property, or one that follows a holder's value. */
  def give(name: String, value: String | Double | Int | Boolean | ReadOnlyProperty[?])(using island: Island): Unit =
    value match {
      case holder: ReadOnlyProperty[?] => island.own(holder.observe(island.setProperty(name, _)))
      case value                       => island.setProperty(name, value)
    }
}
