package com.anjunar.scalaee.ui.testkit.headless

import com.anjunar.scalaee.ui.component.HostNode

import scala.collection.mutable

// The headless backend of the test kit (ARCHITECTURE 18.1, 18.3): native nodes are plain objects, and every native
// operation is recorded in the journal. Node numbers are counted per run, so a log is the same on every platform.
// Single-threaded, as a test is.

/** A native node with DOM-like sibling links, so that inserting before a node and removing one take constant time and a
  * benchmark measures the kernel, not the backend.
  */
final class HNode(val kind: String, val number: Int, val prerendered: Boolean = false) extends HostNode:
  def underlying: Any                 = this
  var parent: HNode | Null            = null
  var first: HNode | Null             = null
  var last: HNode | Null              = null
  var prev: HNode | Null              = null
  var next: HNode | Null              = null
  var text                            = ""
  var slotNames: IndexedSeq[String]   = IndexedSeq.empty
  var slotValues: Array[HNode | Null] = Array.empty
  // Adoption (6.4): the next prerendered child this node hands out while a hydration is open; `closed` once a boundary
  // gave up its range and builds it anew.
  var adoptBegun              = false
  var adoptNext: HNode | Null = null
  var closed                  = false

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

  /** Where this node is: its kinds and positions from the top, for a hydration fault's message. */
  def path: String =
    val parts = mutable.ListBuffer.empty[String]
    var cur: HNode | Null = this
    while cur != null do
      val c = cur
      val p = c.parent
      parts.prepend(if p == null then c.kind else s"${c.kind}[${p.kids.indexWhere(_ eq c)}]")
      cur = p
    parts.mkString(" > ")

  /** The physical tree below this node, with node numbers. */
  def render: String =
    val self = if text.isEmpty then toString else s"$toString\"$text\""
    val slots =
      if slotNames.isEmpty then ""
      else
        slotNames.indices
          .map(i => s"${slotNames(i)}: ${Option(slotValues(i)).fold("-")(_.render)}")
          .mkString("{", ", ", "}")
    val children = if first == null then "" else kids.map(_.render).mkString("[", ", ", "]")
    self + slots + children

/** The journal of native operations, and the node counter. */
object Headless:
  private var counter = 0
  private val ops     = mutable.ArrayBuffer.empty[String]

  /** While true, nothing is recorded (the benchmark). */
  var quiet = false

  /** Receives each operation as it is recorded; the conformance program prints them. */
  var sink: String => Unit = _ => ()

  /** The hydration in progress, if any (6.4, 7.6). */
  var hydration: Hydration | Null = null

  def reset(): Unit =
    counter = 0
    ops.clear()
    hydration = null
    quiet = false

  def newNode(kind: String): HNode =
    counter += 1
    val node = new HNode(kind, counter)
    op(s"create $node")
    node

  def op(text: => String): Unit =
    if !quiet then
      val t = text
      ops += t
      sink(t)

  /** The operations since `mark`, the position `mark()` returned. */
  def mark(): Int                           = ops.length
  def since(mark: Int): Seq[String]         = ops.drop(mark).toSeq
  def count(mark: Int, prefix: String): Int = since(mark).count(_.startsWith(prefix))

/** A server render being adopted (6.4, 7.6), in the headless backend's terms: while it is open, a container whose node
  * came from the server hands out its prerendered children in order; a child of another kind is a fault with its path.
  * When it completes, nothing is adopted any more, and every prerendered node not claimed is a fault.
  */
final class Hydration:
  private val hosts = mutable.ArrayBuffer.empty[HNode]
  val faults        = mutable.ArrayBuffer.empty[String]
  var open          = true

  private[headless] def started(node: HNode): Unit = hosts += node

  def complete(): Unit =
    open = false
    hosts.foreach { node =>
      // A server node that a failed mount removed has nothing left to claim.
      val removed = node.prerendered && node.parent == null
      var c       = node.adoptNext
      while c != null && !removed do
        if c.prerendered then fault(s"not claimed: ${c.path}")
        c = c.next
      node.adoptNext = null
    }

  def fault(message: String): Unit =
    faults += message
    Headless.op(s"hydration fault: $message")

/** A child of another kind than the server's node at its place (7.6). */
final class HydrationMismatch(message: String) extends IllegalStateException(message)
