package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.{Property, ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment}
import org.scalajs.dom

import scala.scalajs.js

/** The browser's side of an `Island` (ARCHITECTURE 16.8), for the program that fills it:
  *
  * {{{
  * IslandElement.define("sales-chart") { island =>
  *   val points = island.property("points", "[]")
  *   island.show(new SalesChart(points, month => island.tell("picked", month)))
  * }
  * }}}
  *
  * The program may come later than the element and what the page has said to it: nothing of that is lost.
  */
final class IslandElement private (val element: dom.HTMLElement) {
  private var properties = List.empty[(String, () => Any)]
  private var owned      = List.empty[Subscription]
  private var held       = ""    // what the field held when it was last asked or told
  private var isChanged  = false // by the user since then

  /** The page's property of this name, and `default` as long as it says nothing: a text, a number or a boolean. */
  def property[T <: String | Double | Boolean](name: String, default: T): ReadOnlyProperty[T] = {
    val holder = Property[T](default)
    define(name, () => holder.get)(next => holder.set(if (next == null || js.isUndefined(next)) default else next.asInstanceOf[T]))
    holder
  }

  /** Makes the island a field, whose `value` is a text. `show` puts one into the island: once now, and again whenever the
    * page has another. `write` says what the user has made of it, and is asked when somebody wants to know, not with every
    * [[changed]].
    */
  def field(write: () => String)(show: String => Unit): Unit = {
    var isShown = false
    val value   = () => {
      if (isChanged) {
        held = write()
        isChanged = false
      }
      held
    }
    define("value", value) { next =>
      val text = if (next == null || js.isUndefined(next)) "" else next.toString
      val same = !isChanged && text == held
      held = text
      isChanged = false
      if (isShown && !same) show(text)
    }
    isShown = true
    show(held)
  }

  /** What the user sees of the island beside its value, as a text: where the cursor is, what is open. `restore` gets it
    * back when the island is filled again somewhere else, after a [[field]]'s value: in a page of a server's that is built
    * again, or when the element was out of the document for a while.
    */
  def view(write: () => String)(restore: String => Unit): Unit =
    define(IslandElement.ViewState, write)(next => if (js.typeOf(next.asInstanceOf[js.Any]) == "string") restore(next.asInstanceOf[String]))

  /** The user has changed what the field holds. */
  def changed(): Unit = {
    isChanged = true
    val _ = element.dispatchEvent(new dom.Event("input", new dom.EventInit { bubbles = true }))
  }

  /** Tells the page of an event of the island's own, with a text that may be JSON. */
  def tell(event: String, detail: String = ""): Unit = {
    val said = js.Dynamic.literal(detail = detail).asInstanceOf[dom.CustomEventInit]
    val _    = element.dispatchEvent(new dom.CustomEvent(event, said))
  }

  private var focused: (() => Unit) | Null = null

  /** What happens when the page gives the island the focus. */
  def onFocus(focus: => Unit): Unit = focused = () => focus

  /** Whether there is something in it that takes the focus. */
  private def takeFocus(): Boolean = focused != null && { focused.nn(); true }

  /** Fills the island with a component, which goes with it. */
  def show[A <: AbstractComponent](component: A, environment: UiEnvironment = UiBrowser.environment()): A = {
    val shown = UiBrowser.render(element, environment)(component)
    own(Subscription.onClose(Runtime.unmount(shown)))
    shown
  }

  /** What is in the island may have the focus one after the other: for the page it is the island that gets it and loses
    * it, with the events of any field.
    */
  private def followFocus(): Unit = {
    def follow(from: String, as: String): Unit = {
      val listener: js.Function1[dom.FocusEvent, Unit] = event => {
        val other = event.relatedTarget.asInstanceOf[dom.Node]
        if (event.target != element && (other == null || !element.contains(other))) { val _ = element.dispatchEvent(new dom.Event(as)) }
      }
      element.addEventListener(from, listener)
      own(Subscription.onClose(element.removeEventListener(from, listener)))
    }
    follow("focusin", "focus")
    follow("focusout", "blur")
  }

  /** Closes `subscription` when the island goes. */
  def own(subscription: Subscription): Unit = owned ::= subscription

  /** Takes over what the page has said, and hears of what it says from now on. */
  private def define(name: String, read: () => Any)(take: Any => Unit): Unit = {
    val said: Any = if (element.hasOwnProperty(name)) element.asInstanceOf[js.Dynamic].selectDynamic(name) else ()
    properties ::= (name, read)
    js.Object.defineProperty(
      element,
      name,
      new js.PropertyDescriptor {
        configurable = true
        enumerable = true
        get = (() => read()): js.Function0[Any]
        set = ((next: Any) => take(next)): js.Function1[Any, Any]
      }
    )
    if (!js.isUndefined(said)) take(said)
  }

  /** The element has gone. If it comes back, it is filled anew, with what it had. */
  private def end(): Unit = {
    val left = properties.map((name, read) => name -> read())
    owned.foreach(_.close())
    left.foreach { (name, value) =>
      js.special.delete(element, name)
      element.asInstanceOf[js.Dynamic].updateDynamic(name)(value.asInstanceOf[js.Any])
    }
  }
}

object IslandElement {

  /** Says what fills the elements `tagName`, from now on and those that the page has already. The name has a hyphen. If the
    * document has a program for them already, that one stays: a browser takes no second one.
    *
    * An island is filled when the page has said what it had to say about it, and the style sheets of the document are there.
    */
  def define(tagName: String)(fill: IslandElement => Unit): Unit = {
    val registry = js.Dynamic.global.customElements

    class Filled extends dom.HTMLElement {
      private var island: IslandElement | Null = null
      private var wantsFocus                   = false

      def connectedCallback(): Unit = soon(styled(() => begin()))

      // An element that is moved goes and comes back at once.
      def disconnectedCallback(): Unit = soon(if (!isConnected) end())

      private def begin(): Unit = if (island == null && isConnected) {
        val filled = new IslandElement(this)
        island = filled
        filled.followFocus()
        fill(filled)
        if (wantsFocus) takeFocus(super.focus())
      }

      private def end(): Unit = if (island != null) {
        val gone = island.nn
        island = null
        gone.end()
      }

      override def focus(): Unit                          = takeFocus(super.focus())
      override def focus(options: dom.FocusOptions): Unit = takeFocus(super.focus(options))

      private def takeFocus(otherwise: => Unit): Unit = {
        wantsFocus = island == null
        if (!wantsFocus && !island.nn.takeFocus()) otherwise
      }
    }

    if (js.isUndefined(registry.get(tagName))) { val _ = registry.define(tagName, js.constructorOf[Filled]) }
  }

  private def soon(task: => Unit): Unit = {
    val run: js.Function0[Unit] = () => task
    val _                       = js.Dynamic.global.queueMicrotask(run)
  }

  /** The style sheets that have not come within [[StylesWithin]]. */
  private val missing = js.Array[dom.Element]()

  /** Goes on when the document has its style sheets: what measures itself would find something else before. */
  private def styled(goOn: () => Unit): Unit = {
    val links   = dom.document.head.querySelectorAll("link[rel~=stylesheet]")
    val waiting = js.Array[dom.Element]()
    var index   = 0
    while (index < links.length) {
      val link = links.item(index)
      if (link.asInstanceOf[js.Dynamic].sheet == null && missing.indexOf(link) < 0) { val _ = waiting.push(link) }
      index += 1
    }
    if (waiting.length == 0) goOn()
    else {
      var isOver       = false
      def over(): Unit = if (!isOver) {
        isOver = true
        goOn()
      }
      val timer = dom.window.setTimeout(() => {
        waiting.foreach(link => { val _ = missing.push(link) })
        over()
      }, StylesWithin)
      val came: js.Function1[dom.Event, Unit] = event => {
        val at = waiting.indexOf(event.currentTarget.asInstanceOf[dom.Element])
        if (at >= 0) { val _ = waiting.splice(at, 1) }
        if (waiting.length == 0) {
          dom.window.clearTimeout(timer)
          over()
        }
      }
      waiting.jsSlice().foreach { link =>
        link.addEventListener("load", came)
        link.addEventListener("error", came)
      }
    }
  }

  private final val StylesWithin = 3000

  /** The property of the element with what [[IslandElement.view]] writes. Somebody else's element may have one too. */
  private[ui] final val ViewState = "viewState"
}
