package com.anjunar.scalaee.ui.javafx.statement

import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.dsl.DslLayer.renderInto
import com.anjunar.scalaee.ui.javafx.fx.FxObservables.{boolProp, observableList, prop, stringProp}
import com.anjunar.scalaee.ui.javafx.statement.Condition.{when, whenElse}
import com.anjunar.scalaee.ui.javafx.statement.DynamicComponentRenderer.dynamic
import com.anjunar.scalaee.ui.javafx.statement.Foreach.{foreach, foreachIndexed}
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.assertCollectable
import com.anjunar.scalaee.ui.javafx.testsupport.{TestRoot, TestContainer, TestLeaf, TestMultiSlot}
import com.anjunar.scalaee.ui.javafx.testsupport.TestDsl.{bodySlot, leaf, multiSlot}
import java.lang.ref.{Reference, WeakReference}
import javafx.collections.transformation.{FilteredList, SortedList}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class ControlFlowAndLeakSpec extends AnyFlatSpec with Matchers {

  "Zero-Marker positioning" should "maintain exact sibling order across nested Condition, Foreach, and Dynamic" in {
    val root       = TestRoot.mount(new TestContainer("root"))
    val showIntro  = boolProp(false)
    val items      = observableList("m1", "m2")
    val activeView = prop[AbstractComponent](new TestLeaf("dyn-1"))

    renderInto(root) {
      leaf("start") {}
      when(showIntro) {
        leaf("intro-a") {}
        leaf("intro-b") {}
      }
      foreach(items) { v =>
        leaf(v) {}
      }
      dynamic(activeView)
      leaf("end") {}
    }

    root.labels shouldBe Vector("start", "m1", "m2", "dyn-1", "end")

    showIntro.set(true)
    root.labels shouldBe Vector("start", "intro-a", "intro-b", "m1", "m2", "dyn-1", "end")

    items.add(1, "m1.5")
    root.labels shouldBe Vector("start", "intro-a", "intro-b", "m1", "m1.5", "m2", "dyn-1", "end")

    activeView.set(new TestLeaf("dyn-2"))
    root.labels shouldBe Vector("start", "intro-a", "intro-b", "m1", "m1.5", "m2", "dyn-2", "end")

    showIntro.set(false)
    items.remove(0)
    root.labels shouldBe Vector("start", "m1.5", "m2", "dyn-2", "end")
  }

  "Single-Slot tear-down-before-mount invariant" should "allow whenElse and dynamic inside a single slot" in {
    val root              = TestRoot.mount(new TestContainer("root"))
    val mode              = boolProp(true)
    var ms: TestMultiSlot = null

    renderInto(root) {
      ms = multiSlot {
        bodySlot {
          whenElse(mode) {
            leaf("branch-true") {}
          } {
            leaf("branch-false") {}
          }
        }
      }
    }

    ms.bodyNode.label shouldBe "branch-true"
    mode.set(false)
    ms.bodyNode.label shouldBe "branch-false"
    mode.set(true)
    ms.bodyNode.label shouldBe "branch-true"
  }

  "Foreach" should "handle FilteredList and SortedList permutations with minimal moves" in {
    val root   = TestRoot.mount(new TestContainer("root"))
    val raw    = observableList("charlie", "alpha", "bravo", "delta")
    val sorted = new SortedList[String](raw, Ordering[String])

    // Start unsorted (comparator null), then sort!
    val unsorted = new SortedList[String](raw)
    renderInto(root) {
      foreach(unsorted) { item =>
        leaf(item) {}
      }
    }
    root.labels shouldBe Vector("charlie", "alpha", "bravo", "delta")

    unsorted.setComparator((a, b) => a.compareTo(b))
    root.labels shouldBe Vector("alpha", "bravo", "charlie", "delta")
    // [alpha, bravo, delta] was already in increasing order (LIS length 3); only `charlie` moved!
    root.moveCallCount shouldBe 1

    val filtered = new FilteredList[String](sorted, s => s.contains("a"))
    val root2    = TestRoot.mount(new TestContainer("root2"))
    renderInto(root2) {
      foreach(filtered) { item =>
        leaf(item) {}
      }
    }
    root2.labels shouldBe Vector("alpha", "bravo", "charlie", "delta")

    filtered.setPredicate(s => s.startsWith("b") || s.startsWith("d"))
    root2.labels shouldBe Vector("bravo", "delta")
  }

  it should "reindex items accurately in foreachIndexed on structural changes" in {
    val root  = TestRoot.mount(new TestContainer("root"))
    val items = observableList("a", "c")

    renderInto(root) {
      foreachIndexed(items) { (v, idx) =>
        leaf(s"$idx:$v") {}
      }
    }
    root.labels shouldBe Vector("0:a", "1:c")

    items.add(1, "b")
    root.labels shouldBe Vector("0:a", "1:b", "2:c")
  }

  "Leak rule" should "leave zero strong references from long-lived JavaFX properties after unmount" in {
    val longLivedSource = stringProp("initial")
    val longLivedFlag   = boolProp(true)
    val longLivedList   = observableList("one", "two")

    val root = TestRoot.mount(new TestContainer("root"))

    def mountAndUnmount(): Seq[WeakReference[AbstractComponent]] = {
      val child = Runtime.mount(
        new AbstractCustomComponent {
          override def compose(): Unit = {
            given AbstractComponent = this
            when(longLivedFlag.map(b => java.lang.Boolean.TRUE == b)) {
              foreach(longLivedList) { item =>
                val label   = leaf(item) {}
                val derived = longLivedSource
                  .map(s => s"$s-$item")
                  .flatMap(combined => stringProp(combined))
                label.ownFx(derived.subscribe(label.setLabel))
              }
            }
          }
        },
        root
      )

      def references(component: AbstractComponent): Seq[WeakReference[AbstractComponent]] =
        new WeakReference(component) +: component.children.flatMap(references)

      try {
        root.labels shouldBe Vector("initial-one", "initial-two")
        references(child)
      } finally Runtime.unmount(child)
    }

    try {
      val refs = mountAndUnmount()
      assertCollectable(refs*)

      longLivedSource.set("updated")
      longLivedFlag.set(false)
      longLivedList.add("three")
      longLivedFlag.set(true)
      root.children shouldBe empty
      root.labels shouldBe empty
    } finally {
      Reference.reachabilityFence(longLivedSource)
      Reference.reachabilityFence(longLivedFlag)
      Reference.reachabilityFence(longLivedList)
      Runtime.unmount(root)
    }
  }
}
