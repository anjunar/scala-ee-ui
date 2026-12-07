package com.anjunar.scalaee.ui.javafx.component

import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, ChildHost, HostNode, Runtime}
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, render, renderInto}
import com.anjunar.scalaee.ui.javafx.testsupport.{TestRoot, TestContainer, TestLeaf, TestMultiSlot}
import com.anjunar.scalaee.ui.javafx.testsupport.TestDsl.{bodySlot, box, headerSlot, leaf, multiSlot}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable

class RuntimeLifecycleSpec extends AnyFlatSpec with Matchers {

  "Runtime.mount" should "bind parent and physical host before compose() runs" in {
    val root                  = TestRoot.mount(new TestContainer("root"))
    var parentSeenInCompose   = false
    var physicalSeenInCompose = false

    final class InspectingChild extends TestLeaf("probe") {
      override def compose(): Unit = {
        parentSeenInCompose = parent.contains(root)
        physicalSeenInCompose = root.labels == Vector("probe")
      }
    }

    Runtime.mount(new InspectingChild, root)
    parentSeenInCompose shouldBe true
    physicalSeenInCompose shouldBe true
  }

  it should "roll back host attachment, child list, and subscriptions when composition fails" in {
    val root          = TestRoot.mount(new TestContainer("root"))
    var cleanedUp     = false
    var leafDisposed  = false

    renderInto(root) {
      leaf("before") {}
    }

    val error = intercept[IllegalStateException] {
      renderInto(root) {
        box("broken") { b ?=>
          b.ownFx(() => cleanedUp = true)
          val inner = leaf("partial") {}
          inner.ownFx(() => leafDisposed = true)
          throw new IllegalStateException("boom")
        }
      }
    }

    error.getMessage shouldBe "boom"
    cleanedUp shouldBe true
    leafDisposed shouldBe true
    root.labels shouldBe Vector("before")
    root.children.size shouldBe 1
  }

  it should "attach rollback cleanup failures as suppressed without masking original error" in {
    val root = TestRoot.mount(new TestContainer("root"))

    val error = intercept[IllegalStateException] {
      renderInto(root) {
        box("broken") { b ?=>
          b.ownFx(() => throw new RuntimeException("cleanup boom"))
          throw new IllegalStateException("original boom")
        }
      }
    }

    error.getMessage shouldBe "original boom"
    error.getSuppressed.map(_.getMessage) should contain("cleanup boom")
  }

  it should "reject mounting children into a non-ChildHost physical leaf" in {
    val root = TestRoot.mount(new TestContainer("root"))

    val error = intercept[IllegalArgumentException] {
      renderInto(root) {
        leaf("not-a-container") {
          leaf("illegal-child") {}
        }
      }
    }

    error.getMessage should include("takes no children")
  }

  "Runtime.unmount" should "detach only the topmost physical host and dispose bottom-up in LIFO order" in {
    val root   = TestRoot.mount(new TestContainer("root"))
    val events = mutable.ArrayBuffer.empty[String]
    var subBox: TestContainer = null

    renderInto(root) {
      subBox = box("sub") { b ?=>
        b.ownFx(() => events += "sub:s1")
        b.ownFx(() => events += "sub:s2")
        val c1 = leaf("c1") {}
        c1.ownFx(() => events += "c1:s1")
        val c2 = leaf("c2") {}
        c2.ownFx(() => events += "c2:s1")
        c2.ownFx(() => events += "c2:s2")
      }
    }

    root.detachCallCount shouldBe 0
    Runtime.unmount(subBox)

    // Only `sub` was detached from `root`; `c1` and `c2` were NOT individually removed from `sub`.
    root.detachCallCount shouldBe 1
    subBox.detachCallCount shouldBe 0

    // Reverse mount order for children (c2 before c1), LIFO for subscriptions within each component.
    events.toVector shouldBe Vector("c2:s2", "c2:s1", "c1:s1", "sub:s2", "sub:s1")
  }

  it should "aggregate disposal errors via addSuppressed while running all remaining cleanups" in {
    val root    = TestRoot.mount(new TestContainer("root"))
    var ranLast = false

    root.ownFx(() => ranLast = true)
    root.ownFx(() => throw new RuntimeException("second failure"))
    root.ownFx(() => throw new IllegalStateException("first failure"))

    val thrown = intercept[IllegalStateException] {
      Runtime.unmount(root)
    }

    thrown.getMessage shouldBe "first failure"
    thrown.getSuppressed.map(_.getMessage) shouldBe Array("second failure")
    ranLast shouldBe true
    root.isDisposed shouldBe true
  }

  it should "be idempotent on dispose() and reject operations on disposed components" in {
    val root = TestRoot.mount(new TestContainer("root"))
    root.dispose()
    root.dispose() // idempotent

    intercept[IllegalStateException](renderInto(root) { leaf("x") {} })
    intercept[IllegalStateException](root.ownFx(() => ()))
    intercept[IllegalStateException](TestRoot.mount(root))
  }

  "Detached children" should "participate in disposal without affecting Zero-Marker order" in {
    val root             = TestRoot.mount(new TestContainer("root"))
    var detachedDisposed = false

    renderInto(root) {
      leaf("first") {}
      val detached = Runtime.mountDetached(new TestContainer("popup"), summon[AbstractComponent])
      detached.ownFx(() => detachedDisposed = true)
      renderInto(detached) {
        leaf("inside-popup") {}
      }
      leaf("second") {}
    }

    root.labels shouldBe Vector("first", "second")
    root.detachedChildren.size shouldBe 1

    Runtime.unmount(root)
    detachedDisposed shouldBe true
  }

  "FxSlotComponent" should "reject direct non-slot children on multi-slot hosts and guard single occupancy" in {
    val root = TestRoot.mount(new TestContainer("root"))
    var ms: TestMultiSlot = null

    renderInto(root) {
      ms = multiSlot {
        headerSlot { leaf("title") {} }
        bodySlot { leaf("content") {} }
      }
    }

    val slots = ms.slots
    slots.headerNode.label shouldBe "title"
    slots.bodyNode.label shouldBe "content"

    intercept[IllegalArgumentException] {
      renderInto(ms) { leaf("unslotted") {} }
    }

    Runtime.unmount(root)
    slots.headerNode shouldBe null
    slots.bodyNode shouldBe null
    intercept[IllegalStateException] { ms.slots }
  }

  "Runtime.move" should "restore the original host and order if attaching a subtree fails" in {
    val source = TestRoot.mount(new TestContainer("source"))
    // A host's attach is all or nothing (UI3): the core takes back what was attached and nothing else, as the browser's
    // and the headless hosts refuse to detach a node they do not hold. scala-jfx's test host failed after attaching.
    val destination = TestRoot.mount(new TestContainer("destination") {
      override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit = {
        if (child.underlying == "b") throw new IllegalStateException("attach failed")
        super.attachChild(child, before)
      }
    })
    Runtime.mount(new TestLeaf("before"), source)
    val branch = Runtime.mount(new AbstractCustomComponent {}, source)
    val a = Runtime.mount(new TestLeaf("a"), branch)
    val b = Runtime.mount(new TestLeaf("b"), branch)
    Runtime.mount(new TestLeaf("c"), branch)
    Runtime.mount(new TestLeaf("after"), source)
    val originalChildren = source.children

    try {
      val error = intercept[IllegalStateException] { Runtime.move(branch, destination, 0) }
      error.getMessage shouldBe "attach failed"
      source.children shouldBe originalChildren
      branch.parent shouldBe Some(source)
      source.labels shouldBe Vector("before", "a", "b", "c", "after")
      destination.children shouldBe empty
      destination.labels shouldBe empty
      Runtime.unmount(a)
      Runtime.unmount(b)
      source.labels shouldBe Vector("before", "c", "after")
    } finally {
      Runtime.unmount(source)
      Runtime.unmount(destination)
    }
  }

  "Runtime.reorderChildren" should "move only minimal non-stationary nodes via LIS" in {
    val root = TestRoot.mount(new TestContainer("root"))
    val items = renderInto(root) {
      () // populate below
    }
    val a = Runtime.mount(new TestLeaf("a"), root)
    val b = Runtime.mount(new TestLeaf("b"), root)
    val c = Runtime.mount(new TestLeaf("c"), root)
    val d = Runtime.mount(new TestLeaf("d"), root)
    val e = Runtime.mount(new TestLeaf("e"), root)

    // Rotate [a, b, c, d, e] -> [e, a, b, c, d]: LIS is [a, b, c, d] (length 4), only `e` moves!
    Runtime.reorderChildren(root, Vector(e, a, b, c, d))
    root.labels shouldBe Vector("e", "a", "b", "c", "d")
    root.moveCallCount shouldBe 1
  }
}
