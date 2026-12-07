package com.anjunar.scala.jfx.core.component

// In scala-jfx's package only to reach its private[jfx] container contract; nothing of scala-jfx is changed.

import com.anjunar.scala.jfx.core.dsl.DslLayer
import com.anjunar.scala.jfx.core.statement.Foreach
import com.anjunar.scala.jfx.core.text.TextValue
import javafx.collections.FXCollections

import java.lang.management.ManagementFactory

/** The node of s2-kernel's headless backend without its log: DOM-like sibling links, constant-time operations. */
final class BNode extends HostNode {
  def underlying: Any            = this
  var parent: BNode | Null       = null
  var first: BNode | Null        = null
  var last: BNode | Null         = null
  var prev: BNode | Null         = null
  var next: BNode | Null         = null
  var text                       = ""

  def insertBefore(child: BNode, before: BNode | Null): Unit = {
    child.parent = this
    if (before == null) {
      child.prev = last
      child.next = null
      if (last != null) last.next = child else first = child
      last = child
    } else {
      child.prev = before.prev
      child.next = before
      if (before.prev != null) before.prev.next = child else first = child
      before.prev = child
    }
  }

  def removeChild(child: BNode): Unit = {
    if (child.prev != null) child.prev.next = child.next else first = child.next
    if (child.next != null) child.next.prev = child.prev else last = child.prev
    child.prev = null
    child.next = null
    child.parent = null
  }
}

class BBox extends AbstractComponent with ChildHost {
  private var self: BNode | Null = null
  override private[jfx] def createHostNode(): HostNode = { self = new BNode; self }

  private def anchor(before: Option[HostNode]): BNode | Null =
    before match {
      case None    => null
      case Some(b) =>
        val node = b.asInstanceOf[BNode]
        if (!(node.parent eq self)) throw new IllegalStateException("anchor is no child")
        node
    }

  override private[jfx] def attachChild(child: HostNode, before: Option[HostNode]): Unit = {
    val c = child.asInstanceOf[BNode]
    if (c.parent != null) throw new IllegalStateException("already a child")
    self.insertBefore(c, anchor(before))
  }

  override private[jfx] def moveChild(child: HostNode, before: Option[HostNode]): Unit = {
    val c = child.asInstanceOf[BNode]
    if (!(c.parent eq self)) throw new IllegalStateException("no child")
    val b = anchor(before)
    self.removeChild(c)
    self.insertBefore(c, b)
  }

  override private[jfx] def detachChild(child: HostNode): Unit = {
    val c = child.asInstanceOf[BNode]
    if (!(c.parent eq self)) throw new IllegalStateException("no child")
    self.removeChild(c)
  }
}

final class BLeaf extends AbstractComponent {
  private var self: BNode | Null = null
  override private[jfx] def createHostNode(): HostNode = { self = new BNode; self }
  def setText(value: String): Unit = self.text = value
}

object BaselineBench {
  private val n = 10000

  private def leaf(text: String)(using parent: AbstractComponent): BLeaf =
    DslLayer.child(new BLeaf) {
      val l = summon[BLeaf]
      TextValue.applyTo(text)(l.setText)(using TextValue.stringTextValue, l)
    }

  private def tree(): BBox = {
    val root = Runtime.mount(new BBox, None)
    DslLayer.renderInto(root) {
      var i = 0
      while (i < n) {
        leaf("x")
        i += 1
      }
    }
    root
  }

  private def leaves(): (Long, Long) = {
    val t0   = System.nanoTime()
    val root = tree()
    val t1   = System.nanoTime()
    Runtime.unmount(root)
    val t2 = System.nanoTime()
    (t1 - t0, t2 - t1)
  }

  private def rows(): (Long, Long, Long) = {
    val list = FXCollections.observableArrayList[Integer]()
    var i    = 0
    while (i < n) { list.add(Integer.valueOf(i)); i += 1 }
    val t0   = System.nanoTime()
    val root = Runtime.mount(new BBox, None)
    DslLayer.renderInto(root) { Foreach.foreach(list)(_ => leaf("x")) }
    val t1 = System.nanoTime()
    list.sort((a: Integer, b: Integer) => b.compareTo(a))
    val t2 = System.nanoTime()
    Runtime.unmount(root)
    val t3 = System.nanoTime()
    (t1 - t0, t2 - t1, t3 - t2)
  }

  private val threads = ManagementFactory.getThreadMXBean.asInstanceOf[com.sun.management.ThreadMXBean]

  private def allocation(): (Long, Long) = {
    val a0   = threads.getCurrentThreadAllocatedBytes
    val root = tree()
    val a1   = threads.getCurrentThreadAllocatedBytes
    Runtime.unmount(root)
    val a2 = threads.getCurrentThreadAllocatedBytes
    ((a1 - a0) / n, (a2 - a1) / n)
  }

  private def usedHeapAfterGc(): Long = {
    var i = 0
    while (i < 5) { System.gc(); i += 1 }
    ManagementFactory.getMemoryMXBean.getHeapMemoryUsage.getUsed
  }

  private def retained(): Long = {
    val before = usedHeapAfterGc()
    val root   = tree()
    val after  = usedHeapAfterGc()
    Runtime.unmount(root)
    (after - before) / n
  }

  private def median(xs: Seq[Long]): Long = xs.sorted.apply(xs.length / 2)

  def main(args: Array[String]): Unit = {
    for (_ <- 1 to 20) { leaves(); rows() }
    val l = (1 to 20).map(_ => leaves())
    val r = (1 to 20).map(_ => rows())
    val a = (1 to 5).map(_ => allocation()).last
    println(s"leaves: mount ${median(l.map(_._1)) / n} ns, unmount ${median(l.map(_._2)) / n} ns per component ($n)")
    println(
      s"foreach: mount ${median(r.map(_._1)) / n} ns, reverse ${median(r.map(_._2)) / n} ns, " +
        s"unmount ${median(r.map(_._3)) / n} ns per row ($n)"
    )
    println(s"leaves: mount allocates ${a._1} B, unmount ${a._2} B per component; retains ${retained()} B")
  }
}
