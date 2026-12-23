package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.DomNodes
import org.scalajs.dom

import scala.scalajs.js

/** What a display has that no server knows, for the display that takes its place (ARCHITECTURE 16.6): where the user is and
  * how far everything is scrolled, and what was typed that the page of the server's may not have got.
  *
  * The two show the same page, built twice. An element is found again by its `id`, a field by its `name` and which one of
  * that name it is, and everything else by its way from the top.
  */
final class Handover private[remote] (from: dom.Element, player: Player, kept: Int, isSamePage: Boolean) {
  import Handover.*

  private var values                     = List.empty[Value]
  private var views                      = List.empty[View]
  private var scrolls                    = List.empty[Scroll]
  private var focus: Spot | Null         = null
  private var selection: js.Array[js.Any] = js.Array()
  private var window: Scroll | Null      = null
  private val length                     = from.textContent.length

  if (isSamePage) {
    window = new Scroll(null, dom.window.pageXOffset, dom.window.pageYOffset)
    player.eachField { field =>
      if (field.isUsers && !field.isFile)
        values ::= new Value(
          new Spot(from, DomNodes.raw(field.element).asInstanceOf[dom.Element]), player.valueOf(field), field.said, field.isChanged || field.toldIn > kept
        )
    }
    val all   = from.getElementsByTagName("*")
    var index = 0
    while (index < all.length) {
      val element = all.item(index)
      if (element.scrollTop > 0 || element.scrollLeft != 0) scrolls ::= new Scroll(new Spot(from, element), element.scrollLeft, element.scrollTop)
      if (Protocol.isIsland(element.tagName)) {
        val state = element.asInstanceOf[js.Dynamic].selectDynamic(ViewState)
        if (js.typeOf(state) == "string") views ::= new View(new Spot(from, element), state)
      }
      index += 1
    }
    val active = dom.document.activeElement
    if (active != null && (active ne from) && from.contains(active)) {
      val island = islandAround(active)
      focus = new Spot(from, if (island == null) active else island)
      val field = active.asInstanceOf[js.Dynamic]
      // Some kinds of fields have no selection, and say so with an error.
      try if (island == null && js.typeOf(field.selectionStart) == "number") selection = js.Array(field.selectionStart, field.selectionEnd, field.selectionDirection)
      catch { case _: js.JavaScriptException => () }
    }
  }

  /** Whether `next` shows enough to take the place without a flicker: everything that has to go there, and not much less
    * than before.
    */
  def fits(next: dom.Element): Boolean =
    !isSamePage || next.textContent.length * 2 >= length && (focus == null || focus.nn.in(next) != null) &&
      values.forall(_.spot.in(next) != null) && scrolls.forall(_.spot.nn.in(next) != null)

  /** The user has begun to go on: where everything was scrolled does not matter any more. */
  def forgetScrolling(): Unit = {
    scrolls = Nil
    window = null
  }

  /** What has found no place by now has none. Only what waits for the user's decision goes on waiting. */
  def forget(): Unit = {
    forgetScrolling()
    focus = null
    views = Nil
    values = values.filter(_.isWaiting)
  }

  /** Puts into `next` what has a place there, and answers whether that was everything. What had none is tried again with
    * the next call, when the page has shown more.
    */
  def give(next: dom.Element): Boolean = {
    values = values.filter(!put(next, _))
    views = views.filter { view =>
      val element = view.spot.in(next)
      if (element != null) element.asInstanceOf[js.Dynamic].updateDynamic(ViewState)(view.state)
      element == null
    }
    if (focus != null) {
      val element = focus.nn.in(next)
      val active  = dom.document.activeElement
      if (active != null && (active ne dom.document.body) && active != element) focus = null // the user is elsewhere
      else if (element != null) {
        focus = null
        val field = element.asInstanceOf[js.Dynamic]
        field.focus(js.Dynamic.literal(preventScroll = true))
        if (selection.length > 0)
          try field.setSelectionRange(selection(0), selection(1), selection(2))
          catch { case _: js.JavaScriptException => () }
      }
    }
    scrolls = scrolls.filter { scroll =>
      val element = scroll.spot.nn.in(next)
      if (element != null) { element.scrollLeft = scroll.left; element.scrollTop = scroll.top }
      element == null || math.abs(element.scrollTop - scroll.top) > 2
    }
    if (window != null) {
      dom.window.scrollTo(window.nn.left.toInt, window.nn.top.toInt)
      if (math.abs(dom.window.pageYOffset - window.nn.top) <= 2) window = null
    }
    values.isEmpty && views.isEmpty && scrolls.isEmpty && focus == null && window == null
  }

  /** A value goes back as if it was typed again, if the page of the server's cannot have it: it was typed after what was
    * kept, or it is in no form whose entries are kept, or a password. In a form that someone else has saved meanwhile it
    * waits until the user takes the entries over, and goes with them if the user drops them. Where nothing was kept, no
    * form says so, and it goes only where the page shows what it was typed over.
    */
  private def put(next: dom.Element, value: Value): Boolean = {
    val element = value.spot.in(next)
    val form    = if (element == null) null else element.closest("form[data-ui-entries]")
    val entries = if (form == null) "" else form.getAttribute("data-ui-entries")
    // A field of a row that is not there may come with the entries.
    val isOpen = if (element == null) next.querySelector("form[data-ui-entries=changed]") != null else entries == "changed"
    if (isOpen) {
      value.isWaiting = true
      false
    } else if (element == null) value.isWaiting
    else {
      val field = element.asInstanceOf[js.Dynamic]
      if ((!value.isWaiting || entries == "taken") && !isTrue(field.disabled) && !isTrue(field.readOnly)) value.value match {
        case checked: Boolean =>
          val shown = isTrue(field.checked)
          if (value.isLate && shown != checked && (kept >= 0 || shown == value.said)) {
            field.checked = checked
            tell(element)
          }
        case text: String =>
          val now    = field.value.asInstanceOf[Any]
          val shown  = now match { case text: String => text; case _ => "" } // an island may have none
          val isGone = shown.isEmpty && (form == null || element.getAttribute("type") == "password")
          if ((value.isLate || isGone) && shown != text && (kept >= 0 || shown == value.said)) {
            field.value = text
            tell(element)
          }
      }
      true
    }
  }

  /** The outermost island that `element` is in, or is. Its program fills it anew, with other elements perhaps. */
  private def islandAround(element: dom.Element): dom.Element | Null = {
    var found: dom.Element | Null = null
    var at                        = element
    while (at ne from) {
      if (Protocol.isIsland(at.tagName)) found = at
      at = at.parentNode.asInstanceOf[dom.Element]
    }
    found
  }

  private def tell(element: dom.Element): Unit = {
    element.dispatchEvent(new dom.Event("input", new dom.EventInit { bubbles = true }))
    val _ = element.dispatchEvent(new dom.Event("change", new dom.EventInit { bubbles = true }))
  }
}

private object Handover {

  /** What the user has entered in a field, and what the page had said was there.
    *
    * @param isLate whether it is not in what was kept
    */
  final class Value(val spot: Spot, val value: String | Boolean, val said: String | Boolean, val isLate: Boolean) {
    var isWaiting = false
  }

  /** What an island says of what the user sees in it (`IslandElement.view`). */
  final class View(val spot: Spot, val state: js.Any)

  final val ViewState = "viewState"

  final class Scroll(val spot: Spot | Null, val left: Double, val top: Double)

  def isTrue(value: js.Any): Boolean = value.asInstanceOf[Any] == true

  /** Where an element is in a page. */
  final class Spot(page: dom.Element, element: dom.Element) {
    private val tag  = element.tagName
    private val id   = element.id
    private val name = element.getAttribute("name")
    private var way  = List.empty[Int]

    // Which one of its name, or its way from the page: among the elements of each parent.
    if (id.isEmpty && name != null) way = count(page) :: Nil
    else if (id.isEmpty) {
      var at = element
      while (at ne page) {
        var index    = 0
        var previous = at.previousElementSibling
        while (previous != null) { index += 1; previous = previous.previousElementSibling }
        way ::= index
        at = at.parentNode.asInstanceOf[dom.Element]
      }
    }

    private def count(page: dom.Element): Int = {
      val all   = page.getElementsByTagName(tag)
      var index = 0
      var found = 0
      while (all.item(index) ne element) {
        if (all.item(index).getAttribute("name") == name) found += 1
        index += 1
      }
      found
    }

    def in(next: dom.Element): dom.Element | Null =
      if (id.isEmpty && name == null) {
        var at: dom.Element | Null = next
        way.foreach(index => if (at != null) at = at.nn.children.item(index))
        if (at == null || at.nn.tagName != tag) null else at
      } else {
        val all   = next.getElementsByTagName(tag)
        var left  = if (way.isEmpty) 0 else way.head
        var index = 0
        var found: dom.Element | Null = null
        while (index < all.length && found == null) {
          val one = all.item(index)
          if (if (id.isEmpty) one.getAttribute("name") == name else one.id == id) {
            if (left == 0) found = one
            left -= 1
          }
          index += 1
        }
        found
      }
  }
}
