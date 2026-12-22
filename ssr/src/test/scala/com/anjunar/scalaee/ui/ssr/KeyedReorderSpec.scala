package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.property.{Equality, Property}
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.browser.{HostElement, HostMutationGuard, HostWriteBlocked, NodeParent, TextNode, CommentNode}
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.{ElementComponent, TextComponent}
import com.anjunar.scalaee.ui.statement.{foreach, KeyedChildren}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import scala.util.Random

class KeyedReorderSpec extends AnyFlatSpec with UiSuite with Matchers {
  private class Probe {
    var writes = 0
    var failAt = Int.MaxValue
  }
  // 1.x instrumented the cursor's insertion host, whose `insertBefore` only moves reached; a mount claimed through the
  // cursor. On this kernel a mount and a move both insert, so the probe counts what 1.x counted: the moves, inserts of a
  // node that is already a child of this host. It keeps the real string nodes and the guard.
  private class CountedParent(delegate: HostElement, probe: Probe) extends NodeParent {
    def insertBefore(child: HostNode, before: Option[HostNode]): Unit = {
      if (child.asInstanceOf[SsrNode].parentElement.contains(delegate)) {
        probe.writes += 1
        if (probe.writes == probe.failAt)
          throw new IllegalStateException("injected insertion failure")
      }
      delegate.insertBefore(child, before)
    }
    def removeChild(child: HostNode): Unit                     = delegate.removeChild(child)
    private[ui] def newElement(tagName: String): HostElement   = delegate.newElement(tagName)
    private[ui] def newText(text: String): TextNode            = delegate.newText(text)
    private[ui] def newComment(text: String): CommentNode      = delegate.newComment(text)
  }
  private class Box(probe: Probe) extends ElementComponent {
    val tagName                                     = "div"
    private lazy val counted                        = new CountedParent(host, probe)
    override private[ui] def nodeParent: NodeParent = counted
  }
  private class Label(val id: Int) extends ElementComponent {
    val tagName                  = "p"
    val text                     = new TextComponent(id.toString)
    override def compose(): Unit = Runtime.mount(text, this)
  }
  private class Fixture(size: Int) {
    val ssr     = new SsrRoot()
    val probe   = new Probe()
    val root    = Ssr.mountRoot(new Box(probe), ssr)
    val items   = Property[Seq[Int]]((0 until size).toVector, Equality.never)
    var created = 0
    var group: KeyedChildren[Int, Int] = null
    DslLayer.renderInto(root) {
      group = foreach(items, identity[Int])(id => { created += 1; DslLayer.child(new Label(id.get)) {} })
    }
    // 1.x's `setItems` reconciled on every call; the holder does with `Equality.never`.
    def setItems(values: Seq[Int]): Unit = items.set(values)
    def labelOf(entry: AbstractComponent): Label = entry.children.head.asInstanceOf[Label]
    def componentFor(key: Int): Option[Label]    = group.children.map(labelOf).find(_.id == key)
    def physical: Vector[Int] =
      "<p>([0-9]+)</p>".r.findAllMatchIn(ssr.collectHtml()).map(_.group(1).toInt).toVector
    def logical: Vector[Int] = group.children.map(labelOf(_).id).toVector
    def close(): Unit        = Runtime.unmount(root)
  }

  for (size <- Vector(500, 50000)) {
    "A keyed rotation" should s"move one host among $size siblings and preserve ownership" in {
      val f = new Fixture(size)
      try {
        val original = f.group.children.toVector
        val target   = (1 until size).toVector :+ 0
        f.probe.writes = 0
        f.setItems(target)
        f.probe.writes shouldBe 1
        f.created shouldBe size
        f.group.children.toVector shouldBe (original.tail :+ original.head)
        f.physical shouldBe target
        original.foreach { child =>
          child.parent shouldBe Some(f.group)
          child.isDisposed shouldBe false
        }
        f.probe.writes = 0
        f.setItems((0 until size).toVector)
        f.probe.writes shouldBe 1
        f.group.children.toVector shouldBe original
        f.probe.writes = 0
        f.setItems((0 until size).toVector)
        f.probe.writes shouldBe 0
      } finally f.close()
    }
  }

  "Permutation reconciliation" should "match an independent minimal-move oracle" in {
    val f      = new Fixture(24)
    val random = new Random(28L)
    try {
      var previous = (0 until 24).toVector
      (0 until 100).foreach { _ =>
        val target = random.shuffle(previous)
        // Quadratic reference LIS, intentionally different from Runtime's binary search.
        val positions = target.map(previous.indexOf)
        val lengths   = Array.fill(positions.size)(1)
        positions.indices.foreach { i =>
          (0 until i).foreach { j =>
            if (positions(j) < positions(i)) lengths(i) = lengths(i).max(lengths(j) + 1)
          }
        }
        f.probe.writes = 0
        f.setItems(target)
        f.probe.writes shouldBe (target.size - lengths.max)
        f.logical shouldBe target
        f.physical shouldBe target
        f.created shouldBe target.size
        previous = target
      }
    } finally f.close()
  }

  it should "append new children then place them before retained hosts without remounting" in {
    val f = new Fixture(5000)
    try {
      val retained = f.componentFor(1).get
      val removed  = f.componentFor(0).get
      val tail     = Runtime.mount(new Label(6000), f.root)
      f.probe.writes = 0
      val target = 5000 +: (1 until 5000).toVector
      f.setItems(target)
      f.probe.writes shouldBe 1
      f.created shouldBe 5001
      removed.isDisposed shouldBe true
      f.componentFor(1).get should be theSameInstanceAs retained
      f.logical shouldBe target
      f.physical shouldBe (target :+ 6000)
      tail.parent shouldBe Some(f.root)
    } finally f.close()
  }

  it should "reject a guarded permutation before any insertion and allow retry" in {
    val f     = new Fixture(5)
    val lease = HostMutationGuard.protect(f.componentFor(1).get.host)
    try {
      f.probe.writes = 0
      intercept[HostWriteBlocked](Runtime.reorderChildren(f.group, f.group.children.reverse))
      f.probe.writes shouldBe 0
      f.logical shouldBe (0 until 5).toVector
      f.physical shouldBe f.logical
    } finally lease.close()
    try {
      f.setItems((0 until 5).reverse.toVector)
      f.physical shouldBe f.logical
    } finally f.close()
  }

  it should "retain accurate ownership after a backend rejects a later insertion" in {
    val f = new Fixture(5)
    try {
      f.probe.writes = 0
      f.probe.failAt = 2
      intercept[IllegalStateException](f.setItems((0 until 5).reverse.toVector))
      f.physical shouldBe f.logical
      f.logical should not be (0 until 5).toVector
      f.group.children.foreach(_.parent shouldBe Some(f.group))
      f.probe.failAt = Int.MaxValue
      f.setItems((0 until 5).reverse.toVector)
      f.logical shouldBe (0 until 5).reverse.toVector
      f.physical shouldBe f.logical
      f.created shouldBe 5
    } finally f.close()
  }

  it should "reject missing, duplicate and foreign children without changing either tree" in {
    val f = new Fixture(3)
    try {
      val original = f.group.children.toVector
      val foreign  = Runtime.mount(new Label(4), f.root)
      f.probe.writes = 0
      intercept[IllegalArgumentException](Runtime.reorderChildren(f.group, original.tail))
      intercept[IllegalArgumentException](
        Runtime.reorderChildren(f.group, original.updated(1, original.head))
      )
      intercept[IllegalArgumentException](
        Runtime.reorderChildren(f.group, original.updated(1, foreign))
      )
      f.probe.writes shouldBe 0
      f.group.children.toVector shouldBe original
      f.physical shouldBe Vector(0, 1, 2, 4)
    } finally f.close()
  }
}
