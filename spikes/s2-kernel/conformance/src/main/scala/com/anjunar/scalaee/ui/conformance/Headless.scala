package com.anjunar.scalaee.ui.conformance

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.*
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.text.TextValue

import scala.collection.mutable
import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration

// A headless backend (18.3): nodes are plain objects, every native operation is recorded. Ids are counted per
// scenario, so the log is the same on every platform.

/** A node with DOM-like sibling links, so that inserting before a node and removing one are constant time and the
  * benchmark measures the kernel, not the backend.
  */
final class HNode(val kind: String, val number: Int, val prerendered: Boolean = false) extends HostNode:
  def underlying: Any = this
  var parent: HNode | Null            = null
  var first: HNode | Null             = null
  var last: HNode | Null              = null
  var prev: HNode | Null              = null
  var next: HNode | Null              = null
  var text                            = ""
  var slotNames: IndexedSeq[String]   = IndexedSeq.empty
  var slotValues: Array[HNode | Null] = Array.empty
  var adoptBegun                      = false
  var adoptNext: HNode | Null         = null

  override def toString: String = if prerendered then s"s:$kind#$number" else s"$kind#$number"

  def kids: Vector[HNode] =
    val b = Vector.newBuilder[HNode]
    var c = first
    while c != null do
      b += c
      c = c.next
    b.result()

  def insertBefore(child: HNode, before: HNode | Null): Unit =
    child.parent = this
    if before == null then
      child.prev = last
      child.next = null
      if last != null then last.next = child else first = child
      last = child
    else
      child.prev = before.prev
      child.next = before
      if before.prev != null then before.prev.next = child else first = child
      before.prev = child

  def removeChild(child: HNode): Unit =
    if child.prev != null then child.prev.next = child.next else first = child.next
    if child.next != null then child.next.prev = child.prev else last = child.prev
    child.prev = null
    child.next = null
    child.parent = null

  def append(child: HNode): Unit = insertBefore(child, null)

  def slot(name: String): HNode | Null = slotValues(slotNames.indexOf(name))

  def setSlot(name: String, value: HostNode | Null): Unit =
    slotValues(slotNames.indexOf(name)) = value.asInstanceOf[HNode | Null]
    Headless.op(s"slot $this.$name = ${if value == null then "-" else value.toString}")

  /** The physical tree below this node. */
  def render: String =
    val self = if text.isEmpty then toString else s"$toString\"$text\""
    val slots =
      if slotNames.isEmpty then ""
      else
        slotNames.indices
          .map(i => s"${slotNames(i)}: ${Option(slotValues(i)).fold("-")(_.render)}")
          .mkString("{", ", ", "}")
    val children = if kids.isEmpty then "" else kids.map(_.render).mkString("[", ", ", "]")
    self + slots + children

object Headless:
  var quiet   = false
  private var counter = 0
  val ops     = mutable.ArrayBuffer.empty[String]

  def reset(): Unit =
    counter = 0
    ops.clear()

  def newNode(kind: String): HNode =
    counter += 1
    val node = new HNode(kind, counter)
    op(s"create $node")
    node

  def op(text: => String): Unit =
    if !quiet then
      val t = text
      ops += t
      println(s"    $t")

  def line(text: => String): Unit = if !quiet then println(text)

  /** The operations since `mark`, the index into `ops` it returned. */
  def mark(): Int                     = ops.length
  def since(mark: Int): Seq[String]   = ops.drop(mark).toSeq
  def count(mark: Int, prefix: String): Int = since(mark).count(_.startsWith(prefix))

final class HeadlessDispatcher extends UiDispatcher:
  var onUiThread = true
  private val queue = mutable.ArrayBuffer.empty[() => Unit]

  def isUiThread: Boolean = onUiThread
  def execute(task: () => Unit): Unit = queue += task
  def schedule(delay: FiniteDuration)(task: => Unit): Subscription =
    val t: () => Unit = () => task
    queue += t
    Subscription.onClose(queue -= t)
  def executionContext: ExecutionContext = ExecutionContext.parasitic

  def runPending(): Unit =
    while queue.nonEmpty do queue.remove(0)()

object LoggingErrors extends UiErrorHandler:
  def handle(error: Throwable, where: String): Unit = Headless.op(s"error at $where: ${error.getMessage}")

/** A child host that keeps its children in a node's list (6.2). It adopts the children of a prerendered node in order
  * (6.4).
  */
trait HContainer extends ChildHost:
  self: AbstractComponent =>

  def containerNode: HNode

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
    val node = containerNode
    if !node.adoptBegun then
      node.adoptBegun = true
      node.adoptNext = node.first
    val candidate = node.adoptNext
    if candidate != null && candidate.prerendered then
      node.adoptNext = candidate.next
      Headless.op(s"adopt $candidate for ${child.getClass.getSimpleName}")
      Some(candidate)
    else None

abstract class HComponent(kind: String) extends PhysicalComponent:
  protected def create(): HostNode = Headless.newNode(kind)
  final def node: HNode            = _host.asInstanceOf[HNode]
  final def ownedCount: Int        = ownedSubscriptions

trait HasSpacing:
  def setSpacing(value: Int): Unit

class Box extends HComponent("box") with HContainer with HasSpacing:
  def containerNode: HNode               = node
  def setSpacing(value: Int): Unit = Headless.op(s"spacing $node = $value")

/** A box that names a child a reorder must not move, as JavaFX does for the focus owner (6.5). */
final class PinBox extends Box:
  var pinned: AbstractComponent | Null = null
  override private[ui] def pinnedChild(wanted: IndexedSeq[AbstractComponent]): Int = wanted.indexWhere(_ eq pinned)

final class Leaf(initial: String = "") extends HComponent("leaf"):
  override protected def create(): HostNode =
    val n = Headless.newNode("leaf")
    n.text = initial
    n
  def setText(value: String): Unit =
    node.text = value
    Headless.op(s"text $node = \"$value\"")

/** A container with two named places and no list of children (6.2). */
final class Frame extends HComponent("frame"):
  override protected def create(): HostNode =
    val n = Headless.newNode("frame")
    n.slotNames = Vector("top", "center")
    n.slotValues = Array(null, null)
    n

  def slot(name: String): SlotComponent =
    new SlotComponent(name, () => node.slot(name), value => node.setSlot(name, value))

/** The place a root goes: outside the tree, never mounted (6.6). */
final class Screen(val containerNode: HNode = new HNode("screen", 0)) extends AbstractComponent with HContainer:
  override private[ui] def createHostNode(): HostNode | Null = containerNode

/** A component without a node, for lifecycle scenarios. */
class Plain extends AbstractCustomComponent:
  final def ownedCount: Int = ownedSubscriptions

// ---------------------------------------------------------------------------------------------------- DSL (8.1, 8.2)

def box(body: Box ?=> Unit)(using AbstractComponent): Box = DslLayer.child(new Box)(body)

def pinBox(body: PinBox ?=> Unit)(using AbstractComponent): PinBox = DslLayer.child(new PinBox)(body)

def leaf[T](text: T)(using tv: TextValue[T], parent: AbstractComponent): Leaf =
  DslLayer.child(new Leaf) {
    val self = summon[Leaf]
    TextValue.applyTo(text)(self.setText)(using tv, self)
  }

def frame(body: Frame ?=> Unit)(using AbstractComponent): Frame = DslLayer.child(new Frame)(body)

def top(body: AbstractComponent ?=> Unit)(using frame: Frame, scope: AbstractComponent): SlotComponent =
  DslLayer.innermostSlotOwner(frame, scope, "top")
  DslLayer.child(frame.slot("top"))(body)

def center(body: AbstractComponent ?=> Unit)(using frame: Frame, scope: AbstractComponent): SlotComponent =
  DslLayer.innermostSlotOwner(frame, scope, "center")
  DslLayer.child(frame.slot("center"))(body)

/** A capability member: compiles only where the innermost component has spacing (8.2, D3). */
def spacing[C <: AbstractComponent](value: Int)(using scope: C)(using ev: C <:< HasSpacing): Unit =
  ev(DslLayer.innermost(scope, scope, "spacing")).setSpacing(value)
