package com.anjunar.scalaee.ui.testkit.headless

import com.anjunar.scalaee.property.{ListStep, Property, ReadOnlyListProperty, Subscription}
import com.anjunar.scalaee.ui.component.*

import scala.collection.mutable

// The headless backend's components (18.1): list containers, single-child places (slots), a virtualised list with
// cells, detached roots, a control that edits a value, a button, and containers that adopt prerendered nodes.

/** A child host that keeps its children in its node's list (6.2). While a hydration is open, a container whose node came
  * from the server hands out its prerendered children in order (6.4, 7.6).
  */
trait HContainer extends ChildHost:
  self: AbstractComponent =>

  def containerNode: HNode

  /** Whether this container's children exist already: its node came from the server. */
  def fromServer: Boolean = containerNode.prerendered

  private def anchor(before: Option[HostNode]): HNode | Null =
    before match
      case None => null
      case Some(b) =>
        val node = b.asInstanceOf[HNode]
        if !(node.parent eq containerNode) then throw new IllegalStateException(s"$node is no child of $containerNode")
        node

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    val c = child.asInstanceOf[HNode]
    if c.parent != null then throw new IllegalStateException(s"$c is already a child of ${c.parent}")
    val b = anchor(before)
    containerNode.insertBefore(c, b)
    Headless.op(s"attach $c -> $containerNode before ${if b == null then "end" else b.toString}")

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    val c = child.asInstanceOf[HNode]
    if !(c.parent eq containerNode) then throw new IllegalStateException(s"$c is no child of $containerNode")
    val b = anchor(before)
    containerNode.removeChild(c)
    containerNode.insertBefore(c, b)
    Headless.op(s"move $c before ${if b == null then "end" else b.toString}")

  override private[ui] def detachChild(child: HostNode): Unit =
    val c = child.asInstanceOf[HNode]
    if !(c.parent eq containerNode) then throw new IllegalStateException(s"$c is no child of $containerNode")
    containerNode.removeChild(c)
    Headless.op(s"detach $c from $containerNode")

  override private[ui] def adoptChild(child: AbstractComponent): Option[HostNode] =
    val session = Headless.hydration
    val node    = containerNode
    if session == null || !session.open || !fromServer || node.closed then None
    else
      if !node.adoptBegun then
        node.adoptBegun = true
        node.adoptNext = node.first
        session.started(node)
      val expected  = child match
        case h: HComponent => h.kind
        case other         => other.getClass.getSimpleName
      val candidate = node.adoptNext
      if candidate == null then
        val message = s"expected $expected at ${node.path} > end, found nothing"
        session.fault(message)
        throw new HydrationMismatch(message)
      else if candidate.kind != expected || !candidate.prerendered then
        val message = s"expected $expected, found ${candidate.path}"
        session.fault(message)
        throw new HydrationMismatch(message)
      else
        node.adoptNext = candidate.next
        Headless.op(s"adopt $candidate for ${child.getClass.getSimpleName}")
        Some(candidate)

/** A component with a native node of the given kind. */
abstract class HComponent(val kind: String) extends PhysicalComponent:
  protected def create(): HostNode = Headless.newNode(kind)
  final def node: HNode            = _host.asInstanceOf[HNode]

  /** How many subscriptions the component holds (18.2: a plain value registers nothing). */
  final def ownedCount: Int = ownedSubscriptions

trait HasSpacing:
  def setSpacing(value: Int): Unit

/** A container with a list of children. */
class Box extends HComponent("box") with HContainer with HasSpacing:
  def containerNode: HNode = node
  def setSpacing(value: Int): Unit =
    UiThread.check("spacing")(using this)
    Headless.op(s"spacing $node = $value")

/** A box that names a child a reorder must not move, as JavaFX does for the focus owner (6.5). */
final class PinBox extends Box:
  var pinned: AbstractComponent | Null = null
  override private[ui] def pinnedChild(wanted: IndexedSeq[AbstractComponent]): Int = wanted.indexWhere(_ eq pinned)

/** One native node that shows a text. */
final class Leaf(initial: String = "") extends HComponent("leaf"):
  override protected def create(): HostNode =
    val n = Headless.newNode("leaf")
    n.text = initial
    n

  def setText(value: String): Unit =
    UiThread.check("text")(using this)
    node.text = value
    Headless.op(s"text $node = \"$value\"")

/** A node with a text and a primary event. The event runs in the environment's batch (9.4); a disabled button, as a
  * toolkit's, raises none.
  */
final class Button extends HComponent("button"):
  private var handler: () => Unit = () => ()
  private var isEnabled           = true

  def setText(value: String): Unit =
    UiThread.check("text")(using this)
    node.text = value
    Headless.op(s"text $node = \"$value\"")

  def setEnabled(value: Boolean): Unit =
    UiThread.check("enabled")(using this)
    isEnabled = value
    Headless.op(s"enabled $node = $value")

  def enabled: Boolean = isEnabled

  def onActivate(action: => Unit): Unit = handler = () => action

  /** The toolkit's primary event. */
  def activate(): Unit =
    checkAlive("activate")
    if !isEnabled then Headless.op(s"activate $node refused: disabled")
    else
      Headless.op(s"activate $node")
      environment.dispatch(handler())

/** A text field, the core's `ValueControl` (9.2): a native edit writes the holder in a batch and marks the control's own
  * write, so that it does not come back as a write to the widget.
  */
final class Field extends HComponent("field") with ValueControl[String]:
  val value: Property[String]          = Property("")
  private var toNative: Subscription   = Subscription.empty

  override def compose(): Unit = toNative = own(value.observe(write))

  private def write(text: String): Unit =
    UiThread.check("text")(using this)
    node.text = if text == null then "" else text
    Headless.op(s"text $node = \"${node.text}\"")

  /** The toolkit's change event after the user typed `text`. */
  def edit(text: String): Unit =
    checkAlive("edit")
    node.text = text
    Headless.op(s"edit $node = \"$text\"")
    environment.dispatch {
      value.set(text)
      toNative.skipPending()
    }

/** A container with two named places and no list of children (6.2). */
final class Frame extends HComponent("frame"):
  override protected def create(): HostNode =
    val n = Headless.newNode("frame")
    n.slotNames = Vector("top", "center")
    n.slotValues = Array(null, null)
    n

  def slot(name: String): SlotComponent =
    new SlotComponent(name, () => node.slot(name), value => node.setSlot(name, value))

/** A virtualised list (6.8): the toolkit owns a fixed number of cells and fills them with the items in view; the
  * content of each cell is a detached child of the list, built by the core's `CellMount`. A change of the items is
  * translated into the toolkit's notification per step, without a diff, and the cells in view are refreshed.
  */
final class HList[V](items: ReadOnlyListProperty[V], visible: Int) extends HComponent("list"):
  private val mounts                   = mutable.ArrayBuffer.empty[CellMount[V]]
  private var cellNodes: Vector[HNode] = Vector.empty
  private var first                    = 0

  override protected def create(): HostNode =
    val n = Headless.newNode("list")
    cellNodes = Vector.fill(visible) {
      val cell = Headless.newNode("cell")
      cell.slotNames = Vector("graphic")
      cell.slotValues = Array(null)
      n.append(cell)
      cell
    }
    n

  def cells: Vector[HNode] = cellNodes

  def install(renderer: CellRenderer[V]): Unit =
    checkAlive("cell")
    require(mounts.isEmpty, "A list has one cell renderer.")
    cellNodes.foreach(cell => mounts += new CellMount[V](this, renderer, graphic => cell.setSlot("graphic", graphic)))
    own(items.onChange { change =>
      if !isDisposed then
        change.steps.foreach(step => Headless.op(s"notify $node ${Steps.name(step)}"))
        refresh()
    })
    refresh()

  /** The toolkit scrolls: the cells now show the items from `index` on. */
  def scrollTo(index: Int): Unit =
    first = index
    Headless.op(s"scroll $node to $index")
    refresh()

  /** The toolkit discards its cells. */
  def discardCells(): Unit = mounts.foreach(_.release())

  def mountedContents: Int = mounts.count(_.isMounted)

  private def refresh(): Unit =
    var i = 0
    while i < mounts.length do
      val index = first + i
      if index < items.size then mounts(i).show(items(index)) else mounts(i).clear()
      i += 1

/** A hydration boundary (7.6): its range is adopted if it can be, and built anew if a fault occurs in it. */
final class Boundary(body: AbstractComponent ?=> Unit) extends HComponent("boundary") with HContainer:
  def containerNode: HNode = node

  override def compose(): Unit =
    try body(using this)
    catch
      case mismatch: HydrationMismatch =>
        Headless.op(s"boundary $node builds its range anew")
        children.reverse.foreach(Runtime.unmount)
        node.closed = true
        node.adoptNext = null
        node.kids.filter(_.prerendered).foreach { stale =>
          node.removeChild(stale)
          Headless.op(s"discard $stale")
        }
        body(using this)

/** The place a root goes: outside the tree, never mounted (6.6). `fromServer` when its children came from a server. */
final class Screen(val containerNode: HNode = new HNode("screen", 0), server: Boolean = false)
    extends AbstractComponent
    with HContainer:
  override private[ui] def createHostNode(): HostNode | Null = containerNode
  override def fromServer: Boolean                           = server

/** A component without a node, for lifecycle scenarios. */
class Plain extends AbstractCustomComponent:
  final def ownedCount: Int = ownedSubscriptions

object Steps:
  def name(step: ListStep[?]): String = step match
    case ListStep.Inserted(i, es)     => s"Inserted($i,${es.mkString("[", ",", "]")})"
    case ListStep.Removed(i, es)      => s"Removed($i,${es.mkString("[", ",", "]")})"
    case ListStep.Replaced(i, os, ns) => s"Replaced($i,${os.mkString("[", ",", "]")},${ns.mkString("[", ",", "]")})"
    case ListStep.Moved(f, t)         => s"Moved($f,$t)"
    case ListStep.Permuted(f, p)      => s"Permuted($f,${p.mkString("[", ",", "]")})"
