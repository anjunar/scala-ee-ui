package com.anjunar.scalaee.ui.u0.dom

import com.anjunar.scalaee.property.{Property, Subscription}
import com.anjunar.scalaee.ui.component.*
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.text.TextValue
import org.scalajs.dom

import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration
import scala.scalajs.js

// U0's browser backend for spike S2's kernel (docs/ARCHITECTURE.md 6.2): a native node is a DOM node. Throwaway code,
// as small as the programs of U0 need: elements, text, a text input, click and input events. The DSL mirrors the shape
// of scalajs-ui's (`div { span { text(...) } }`); it is not 2.0's DSL.

final class DomNode(val node: dom.Node) extends HostNode:
  def underlying: Any = node

/** A component whose DOM node takes its children. */
trait DomContainer extends ChildHost:
  self: AbstractComponent =>

  def containerNode: dom.Node

  private def anchor(before: Option[HostNode]): dom.Node | Null = before match
    case Some(b) => b.asInstanceOf[DomNode].node
    case None    => null

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    containerNode.insertBefore(child.asInstanceOf[DomNode].node, anchor(before).asInstanceOf[dom.Node])

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    containerNode.insertBefore(child.asInstanceOf[DomNode].node, anchor(before).asInstanceOf[dom.Node])

  override private[ui] def detachChild(child: HostNode): Unit =
    containerNode.removeChild(child.asInstanceOf[DomNode].node)

/** A component with a DOM element. */
abstract class DomElement(tag: String) extends PhysicalComponent:
  protected def create(): HostNode = new DomNode(dom.document.createElement(tag))
  final def element: dom.html.Element = _host.asInstanceOf[DomNode].node.asInstanceOf[dom.html.Element]

  /** Listens to `event` while this component lives; the handler runs in a batch (ADR-UI10). */
  final def listen(event: String)(handler: dom.Event => Unit): Unit =
    val env = environment
    val listener: js.Function1[dom.Event, Unit] = (e: dom.Event) => env.dispatch(handler(e))
    element.addEventListener(event, listener)
    own(Subscription.onClose(element.removeEventListener(event, listener)))

class Div    extends DomElement("div") with DomContainer:
  def containerNode: dom.Node = element
class Span   extends DomElement("span") with DomContainer:
  def containerNode: dom.Node = element
class Label  extends DomElement("label") with DomContainer:
  def containerNode: dom.Node = element
class Button extends DomElement("button") with DomContainer:
  def containerNode: dom.Node = element
class Ul     extends DomElement("ul") with DomContainer:
  def containerNode: dom.Node = element
class Li     extends DomElement("li") with DomContainer:
  def containerNode: dom.Node = element

final class Text extends PhysicalComponent:
  protected def create(): HostNode = new DomNode(dom.document.createTextNode(""))
  def setText(value: String): Unit =
    val node = _host.asInstanceOf[DomNode].node
    if node.textContent != value then node.textContent = value

/** A text input whose value is a holder, kept equal to the DOM's value in both directions. */
final class TextInput extends DomElement("input"):
  val value: Property[String] = Property("")

  override def compose(): Unit =
    val input = element.asInstanceOf[dom.html.Input]
    input.value = value.get
    own(value.observe(v => if input.value != v then input.value = v))
    listen("input")(_ => value.set(input.value))

/** The page element a tree is mounted into; outside the tree. */
final class DomRoot(val containerNode: dom.Node) extends AbstractComponent with DomContainer:
  override private[ui] def createHostNode(): HostNode | Null = new DomNode(containerNode)

/** The browser's UI thread: one thread, the event loop. */
object BrowserDispatcher extends UiDispatcher:
  def isUiThread: Boolean              = true
  def execute(task: () => Unit): Unit  = js.timers.setTimeout(0)(task())
  def schedule(delay: FiniteDuration)(task: => Unit): Subscription =
    val handle = js.timers.setTimeout(delay)(task)
    Subscription.onClose(js.timers.clearTimeout(handle))
  def executionContext: ExecutionContext = scala.scalajs.concurrent.JSExecutionContext.queue

object ConsoleErrors extends UiErrorHandler:
  def handle(error: Throwable, where: String): Unit = dom.console.error(s"$where: $error")

/** A virtual root that runs the page's block. */
final class Page(body: AbstractComponent ?=> Unit) extends AbstractCustomComponent:
  override def compose(): Unit = body(using this)

object Browser:
  val environment: UiEnvironment = UiEnvironment(BrowserDispatcher, ConsoleErrors)

  /** Mounts `body` into `container`; the returned root is unmounted with `Runtime.unmount`. */
  def mount(container: dom.Element)(body: AbstractComponent ?=> Unit): Page =
    DslLayer.root(new Page(body), new DomRoot(container), environment) {}

// ------------------------------------------------------------------------------------------------------------------ DSL

def div(body: Div ?=> Unit)(using AbstractComponent): Div         = DslLayer.child(new Div)(body)
def span(body: Span ?=> Unit)(using AbstractComponent): Span      = DslLayer.child(new Span)(body)
def label(body: Label ?=> Unit)(using AbstractComponent): Label   = DslLayer.child(new Label)(body)
def button(body: Button ?=> Unit)(using AbstractComponent): Button = DslLayer.child(new Button)(body)
def ul(body: Ul ?=> Unit)(using AbstractComponent): Ul            = DslLayer.child(new Ul)(body)
def li(body: Li ?=> Unit)(using AbstractComponent): Li            = DslLayer.child(new Li)(body)
def textInput(body: TextInput ?=> Unit)(using AbstractComponent): TextInput = DslLayer.child(new TextInput)(body)

def text[T](value: T)(using tv: TextValue[T], parent: AbstractComponent): Text =
  DslLayer.child(new Text) {
    val self = summon[Text]
    TextValue.applyTo(value)(self.setText)(using tv, self)
  }

/** The innermost element's CSS classes. */
def classes(value: String)(using scope: AbstractComponent): Unit = scope match
  case e: DomElement => e.element.className = value
  case other         => throw new IllegalStateException(s"classes on ${other.getClass.getSimpleName}")

/** A click handler of the innermost element, run in a batch. */
def onClick(handler: => Unit)(using scope: AbstractComponent): Unit = scope match
  case e: DomElement => e.listen("click")(_ => handler)
  case other         => throw new IllegalStateException(s"onClick on ${other.getClass.getSimpleName}")

def placeholder(value: String)(using input: TextInput): Unit = input.element.setAttribute("placeholder", value)
