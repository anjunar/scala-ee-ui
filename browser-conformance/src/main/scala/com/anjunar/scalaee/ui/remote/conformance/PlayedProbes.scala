package com.anjunar.scalaee.ui.remote.conformance

import com.anjunar.scalaee.ui.browser.conformance.*
import com.anjunar.scalaee.ui.browser.{DomHostElement, HostElement, RenderRoot}
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode}
import com.anjunar.scalaee.ui.remote.*
import com.anjunar.scalaee.ui.ssr.SsrHostElement
import com.anjunar.scalaee.ui.ssr.conformance.StringReader
import com.anjunar.scalaee.ui.testkit.NativeTree
import org.scalajs.dom

/** Tier 1 for a page on a server and the browser that shows it (16.2): the scenario's tree goes into the mirror, a
  * snapshot reads what the player made of the batches, and a click or an edit comes back as the message a browser sends.
  */
abstract class PlayedProbe extends BrowserProbe:
  private var tree: RemoteTree | Null = null
  private var page: Player | Null     = null
  private var sent                    = 0

  /** An empty element of the backend that shows the page, and how its nodes are read. */
  protected def container(): HostElement
  protected def shown: NodeReader

  protected final def player: Player = page.nn

  protected def renderRoot(): AbstractComponent & RenderRoot =
    sent = 0
    tree = new RemoteTree(new JournalErrors)
    page = new Player(container(), (id, event, _) => happened(id, event))
    tree.nn.root

  protected final def play(): Unit =
    val batch = tree.nn.batch()
    if batch != null then
      val _ = player.play(batch.nn)

  /** The browser's part: what a field holds now goes with its event. */
  protected final def happened(id: Int, event: String): Unit =
    val out = new java.lang.StringBuilder
    sent += 1
    out.append('[').append(sent).append(',').append(player.applied).append(",[")
    if event == "input" then
      player.edit(id)
      out.append(id).append(',').append(player.edits(id)).append(',')
      Json.string(player.node(id).asInstanceOf[HostElement].property[String]("value").getOrElse(""), out)
    out.append("],").append(id).append(',')
    Json.string(event, out)
    tree.nn.receive(RemoteMessage.parse(out.append(']').toString))

  /** The number of the element that shows `component`, once the browser has it. */
  protected final def idOf(component: AbstractComponent): Int =
    play()
    component.hostNodeOption.get.asInstanceOf[RemoteNode].id

  object reader extends NodeReader:
    def isAttached(node: HostNode): Boolean = node.asInstanceOf[RemoteNode].parentElement != null
    def isAnchor(node: HostNode): Boolean   = node.isInstanceOf[RemoteComment]
    def describe(node: HostNode): String = node match
      case text: RemoteText       => s"text \"${text.getText}\""
      case comment: RemoteComment => s"comment ${comment.text}"
      case element: RemoteElement => element.tagName
      case other                  => other.getClass.getSimpleName
    def tree(node: HostNode): NativeTree =
      play()
      val id = node.asInstanceOf[RemoteNode].id
      if id == 0 then NativeTree(describe(node)) else shown.tree(player.node(id))

/** On the string backend's nodes, on Node.js and on the JVM, where nothing happens by itself: the message is all there
  * is of a click.
  */
object PlayedStringProbe extends PlayedProbe:
  def name: String                       = "played-string"
  protected def container(): HostElement = new SsrHostElement("div")
  protected def shown: NodeReader        = StringReader

  protected def click(button: ProbeButton): Unit = happened(idOf(button), "click")

  protected def type_(field: Field, text: String): Unit =
    val id = idOf(field)
    player.node(id).asInstanceOf[HostElement].setProperty("value", text)
    happened(id, "input")

/** On the DOM, with the browser's own events. */
object PlayedDomProbe extends PlayedProbe:
  def name: String                = "played-dom"
  protected def shown: NodeReader = DomReader

  private var section: dom.Element | Null = null

  protected def container(): HostElement =
    if section != null then section.nn.remove()
    section = dom.document.createElement("section")
    dom.document.body.appendChild(section.nn)
    new DomHostElement(section.nn)

  private def native(component: AbstractComponent): dom.Node =
    player.node(idOf(component)).underlying.asInstanceOf[dom.Node]

  protected def click(button: ProbeButton): Unit =
    native(button).asInstanceOf[dom.html.Element].click()

  protected def type_(field: Field, text: String): Unit =
    val input = native(field).asInstanceOf[dom.html.Input]
    input.value = text
    input.dispatchEvent(new dom.Event("input"))
