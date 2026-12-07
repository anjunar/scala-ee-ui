package com.anjunar.scalaee.ui.browser.conformance

import com.anjunar.scalaee.ui.browser.{DomRoot, HydratingRoot, RenderRoot}
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode}
import com.anjunar.scalaee.ui.testkit.NativeTree
import org.scalajs.dom

/** Reads the DOM: text nodes, elements, and the comments the browser uses as anchors. */
object DomReader extends NodeReader:
  private def dom_(node: HostNode): dom.Node = node.underlying.asInstanceOf[dom.Node]

  def isAttached(node: HostNode): Boolean = dom_(node).parentNode != null
  def isAnchor(node: HostNode): Boolean   = dom_(node).nodeType == Comment
  def describe(node: HostNode): String    = name(dom_(node))
  def tree(node: HostNode): NativeTree    = read(dom_(node))

  private val Text    = 3
  private val Comment = 8

  private def name(node: dom.Node): String = node.nodeType match
    case Text    => s"text \"${node.nodeValue}\""
    case Comment => s"comment ${node.nodeValue}"
    case _       => node.nodeName.toLowerCase

  private def read(node: dom.Node): NativeTree = node.nodeType match
    case Text => NativeTree("text", node.nodeValue)
    case _ =>
      val element = node.asInstanceOf[dom.Element]
      element.tagName.toLowerCase match
        case "input"  => NativeTree("input", element.asInstanceOf[dom.html.Input].value)
        case "button" => NativeTree("button", element.textContent)
        case tag =>
          val kids = (0 until element.childNodes.length).map(element.childNodes(_))
          NativeTree(tag, children = kids.filter(_.nodeType != Comment).map(read))

/** A probe on the DOM in a browser: a fresh container in the document for every scenario. */
abstract class DomProbeBase extends BrowserProbe:
  def reader: NodeReader = DomReader

  protected var container: dom.Element | Null = null

  override def reset(): Unit =
    super.reset()
    if container != null then container.nn.remove()
    container = dom.document.createElement("section")
    dom.document.body.appendChild(container.nn)

  protected def click(button: ProbeButton): Unit =
    button.host.underlying.asInstanceOf[dom.html.Element].click()

  // The user's typing: the widget's value changes, then the browser fires `input`.
  protected def type_(field: Field, text: String): Unit =
    val input = field.host.underlying.asInstanceOf[dom.html.Input]
    input.value = text
    input.dispatchEvent(new dom.Event("input"))

/** Tier 1 on the DOM of a client render (`DomRoot`). */
object DomProbe extends DomProbeBase:
  def name: String = "dom"

  protected def renderRoot(): AbstractComponent & RenderRoot = new DomRoot(container.nn)

/** Tier 1 on the DOM a hydration adopted (`HydratingRoot`): the root's element comes from the server's markup, the
  * hydration completes, and the scenario builds everything else into the adopted element.
  */
object HydratingProbe extends DomProbeBase:
  def name: String = "hydrating"

  private var root: HydratingRoot | Null = null

  protected def renderRoot(): AbstractComponent & RenderRoot =
    container.nn.innerHTML = "<div></div>"
    root = new HydratingRoot(container.nn)
    root.nn

  override protected def mounted(box: Box): Unit =
    root.nn.completeHydration()
    require(box.host.underlying.asInstanceOf[AnyRef] eq container.nn.firstChild, "the root box adopted the server's element")
