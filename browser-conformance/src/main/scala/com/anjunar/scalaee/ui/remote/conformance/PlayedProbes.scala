package com.anjunar.scalaee.ui.remote.conformance

import com.anjunar.scalaee.ui.browser.conformance.*
import com.anjunar.scalaee.ui.browser.{HostElement, RenderRoot}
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

  /** The player of an empty browser, and how its nodes are read. */
  protected def empty(): Player
  protected def shown: NodeReader

  protected final def player: Player = page.nn

  protected def renderRoot(): AbstractComponent & RenderRoot =
    tree = new RemoteTree(new JournalErrors)
    page = empty()
    tree.nn.root

  protected final def play(): Unit =
    val batch = tree.nn.batch()
    if batch != null then show(batch.nn)

  protected def show(batch: String): Unit =
    val _ = player.play(batch)

  /** The browser's part: its message comes to the page. */
  protected final def receive(message: String): Unit = tree.nn.receive(RemoteMessage.parse(message))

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
  protected def shown: NodeReader        = StringReader
  private var sent                       = 0

  protected def empty(): Player =
    sent = 0
    new Player(new SsrHostElement("div"), (_, _, _, _) => ())

  private def happened(id: Int, event: String): Unit =
    val out = new java.lang.StringBuilder
    sent += 1
    out.append('[').append(sent).append(',').append(player.applied).append(",[")
    player.takeEdits(sent) { (field, edits, value) =>
      out.append(field).append(',').append(edits).append(',')
      Json.string(value.toString, out)
    }
    out.append("],")
    Json.string(event, out)
    receive(out.append(",[],").append(id).append(",0]").toString)

  protected def click(button: ProbeButton): Unit = happened(idOf(button), "click")

  protected def type_(field: Field, text: String): Unit =
    val id = idOf(field)
    player.node(id).asInstanceOf[HostElement].setProperty("value", text)
    player.edit(id)
    happened(id, "input")

/** On the DOM, with the browser's own events. */
object PlayedDomProbe extends PlayedProbe:
  def name: String                = "played-dom"
  protected def shown: NodeReader = DomReader

  private var section: dom.Element | Null = null
  private var view: LivePageView | Null   = null

  protected def empty(): Player =
    if section != null then section.nn.remove()
    section = dom.document.createElement("section")
    dom.document.body.appendChild(section.nn)
    view = new LivePageView(section.nn)
    view.nn.connect(receive)
    view.nn.player

  override protected def show(batch: String): Unit = view.nn.receive(batch)

  private def native(component: AbstractComponent): dom.Node =
    player.node(idOf(component)).underlying.asInstanceOf[dom.Node]

  protected def click(button: ProbeButton): Unit =
    native(button).asInstanceOf[dom.html.Element].click()
    view.nn.flush()

  protected def type_(field: Field, text: String): Unit =
    val input = native(field).asInstanceOf[dom.html.Input]
    input.value = text
    input.dispatchEvent(new dom.Event("input"))
    view.nn.flush()
