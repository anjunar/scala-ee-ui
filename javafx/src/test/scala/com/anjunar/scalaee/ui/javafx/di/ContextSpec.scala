package com.anjunar.scalaee.ui.javafx.di

import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.dsl.DslLayer.renderInto
import com.anjunar.scalaee.ui.javafx.fx.FxObservables.boolProp
import com.anjunar.scalaee.ui.javafx.statement.Condition.when
import com.anjunar.scalaee.ui.javafx.statement.Foreach.foreach
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.assertCollectable
import com.anjunar.scalaee.ui.javafx.testsupport.TestDsl.{bodySlot, box, leaf, multiSlot}
import com.anjunar.scalaee.ui.javafx.testsupport.{TestRoot, TestContainer, TestLeaf}
import java.lang.ref.{Reference, WeakReference}
import org.scalatest.OptionValues
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class ContextSpec extends AnyFlatSpec with Matchers with OptionValues {

  "Context" should "resolve the nearest provider including self, with separate keys and roots" in {
    val theme     = Context.create[String]("setting")
    val fontSize  = Context.create[Int]("setting")
    val unused    = Context.create[String]("setting")
    val root      = TestRoot.mount(new TestContainer)
    val otherRoot = TestRoot.mount(new TestContainer)

    try {
      theme.inject(using root) shouldBe None
      renderInto(root) {
        theme.provide("light")
        theme.inject shouldBe Some("light")
        fontSize.provide(14)

        box("override") {
          theme.provide("dark")
          leaf("nested") {
            theme.inject shouldBe Some("dark")
            fontSize.inject shouldBe Some(14)
            unused.inject shouldBe None
          }
        }
        leaf("sibling") { theme.inject shouldBe Some("light") }
      }

      theme.inject(using otherRoot) shouldBe None
      fontSize.inject(using otherRoot) shouldBe None
    } finally {
      Runtime.unmount(root)
      Runtime.unmount(otherRoot)
    }
  }

  it should "inherit through virtual scopes, named slots and detached children during composition" in {
    val theme                   = Context.create[String]("theme")
    val shown                   = boolProp(true)
    val root                    = TestRoot.mount(new TestContainer)
    var popup: Option[TestLeaf] = None

    try {
      renderInto(root) {
        multiSlot {
          theme.provide("slot theme")
          bodySlot {
            when(shown) { branch ?=>
              foreach(Seq("body")) { text =>
                leaf(text) { theme.inject shouldBe Some("slot theme") }
              }
              popup = Some(
                Runtime.mountDetached(
                  new TestLeaf("popup") {
                    override def compose(): Unit =
                      theme.inject(using this) shouldBe Some("slot theme")
                  },
                  branch
                )
              )
            }
          }
        }
      }
      popup.value.isDisposed shouldBe false
      shown.set(false)
      popup.value.isDisposed shouldBe true
    } finally Runtime.unmount(root)
  }

  it should "release provided services on disposal even when another cleanup fails" in {
    val key   = Context.create[Object]("service")
    val owner = TestRoot.mount(new TestContainer)

    def unmountWithService(): WeakReference[Object] = {
      val service   = new Object()
      val reference = new WeakReference(service)
      key.provide(service)(using owner)
      owner.ownFx(() => throw new IllegalStateException("cleanup failed"))
      intercept[IllegalStateException](Runtime.unmount(owner)).getMessage shouldBe "cleanup failed"
      reference
    }

    val ref = unmountWithService()
    try {
      assertCollectable(ref)
      intercept[IllegalStateException](key.inject(using owner))
      intercept[IllegalStateException](key.provide(new Object())(using owner))
    } finally Reference.reachabilityFence(owner)
  }

  "Context-aware moves" should "reject a different service instance before changing the tree" in {
    final case class Service(name: String)
    val key  = Context.create[Service]("service")
    val root = TestRoot.mount(new TestContainer)
    try {
      val before      = Service("same")
      val after       = Service("same")
      val source      = Runtime.mount(new TestContainer("source"), root)
      val destination = Runtime.mount(new TestContainer("destination"), root)
      key.provide(before)(using source)
      key.provide(after)(using destination)
      val child = Runtime.mount(new TestLeaf("child"), source)

      intercept[IllegalArgumentException](
        Runtime.move(child, destination, 0)
      ).getMessage should include("different inherited contexts")
      child.parent shouldBe Some(source)
      key.inject(using child).value should be theSameInstanceAs before
      source.labels shouldBe Vector("child")
      destination.labels shouldBe empty

      key.provide(before)(using destination)
      Runtime.move(child, destination, 0)
      child.parent shouldBe Some(destination)
      key.inject(using child).value should be theSameInstanceAs before
    } finally Runtime.unmount(root)
  }

  it should "allow a move when the subtree shadows the changed ancestor binding" in {
    val key  = Context.create[String]("theme")
    val root = TestRoot.mount(new TestContainer)
    try {
      val source      = Runtime.mount(new TestContainer("source"), root)
      val destination = Runtime.mount(new TestContainer("destination"), root)
      val subtree     = Runtime.mount(new TestContainer("subtree"), source)
      val child       = Runtime.mount(new TestLeaf("child"), subtree)
      key.provide("source")(using source)
      key.provide("destination")(using destination)
      key.provide("local")(using subtree)

      Runtime.move(subtree, destination, 0)
      key.inject(using child) shouldBe Some("local")
      destination.labels shouldBe Vector("subtree")
    } finally Runtime.unmount(root)
  }
}
