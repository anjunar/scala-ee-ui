package com.anjunar.scalaee.ui.javafx.dsl

import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.dsl.DslScopeException
import com.anjunar.scalaee.ui.dsl.DslLayer.renderInto
import com.anjunar.scalaee.ui.javafx.dsl.LayoutDsl.{alignment, spacing}
import com.anjunar.scalaee.ui.javafx.fx.FxObservables.{boolProp, doubleProp, intProp}
import com.anjunar.scalaee.ui.javafx.statement.Condition.when
import com.anjunar.scalaee.ui.javafx.testsupport.{TestContainer, TestRoot}
import com.anjunar.scalaee.ui.javafx.testsupport.TestDsl.{bodySlot, box, box2, headerSlot, leaf, multiSlot}
import javafx.geometry.Pos
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class DslScopeAndSpikeSpec extends AnyFlatSpec with Matchers {

  "Compile-time Innermost Rule (Phase 1a Spike)" should "resolve shared capabilities to the innermost component" in {
    val root               = TestRoot.mount(new TestContainer("root"))
    var outer: TestContainer = null
    var inner: TestContainer = null

    renderInto(root) {
      outer = box("outer") {
        spacing = 12 // Int literal widening works alongside Observable overload!
        alignment = Pos.CENTER

        inner = box2("inner") {
          spacing = 8.0
          alignment = Pos.BOTTOM_RIGHT
        }
      }
    }

    outer.getSpacingValue shouldBe 12.0
    outer.getAlignmentValue shouldBe Pos.CENTER
    inner.getSpacingValue shouldBe 8.0
    inner.getAlignmentValue shouldBe Pos.BOTTOM_RIGHT
  }

  it should "support reactive Observable properties on the same capability name" in {
    val root    = TestRoot.mount(new TestContainer("root"))
    val gapProp = doubleProp(6.0)
    val count   = intProp(3)
    var b1: TestContainer = null
    var b2: TestContainer = null

    renderInto(root) {
      b1 = box("b1") {
        spacing = gapProp
      }
      b2 = box("b2") {
        spacing = count.map(_.doubleValue() * 4.0)
      }
    }

    b1.getSpacingValue shouldBe 6.0
    b2.getSpacingValue shouldBe 12.0

    gapProp.set(18.0)
    count.set(5)
    b1.getSpacingValue shouldBe 18.0
    b2.getSpacingValue shouldBe 20.0
  }

  it should "reject Outer-Capture at COMPILE TIME under Scala 3.9.0" in {
    val root = TestRoot.mount(new TestContainer("root"))
    val cond = boolProp(true)

    renderInto(root) {
      box("outer") {
        // 1. Inside a non-HasSpacing child (`TestLeaf`), `spacing = 8` MUST NOT capture `outer`!
        assertDoesNotCompile("""
          leaf("x") {
            spacing = 8
          }
        """)

        // 2. Inside a virtual `when` block, `spacing = 8` MUST NOT capture `outer`!
        assertDoesNotCompile("""
          when(cond) {
            spacing = 8
          }
        """)
      }

      // 3. Without any HasSpacing in scope, `spacing = 8` fails at compile time.
      assertDoesNotCompile("""
        leaf("standalone") {
          spacing = 8
        }
      """)
    }
  }

  "Slot factory Innermost Rule" should "allow virtual control-flow wrappers but reject intervening physical hosts" in {
    val root = TestRoot.mount(new TestContainer("root"))
    val show = boolProp(true)

    renderInto(root) {
      val ms = multiSlot {
        when(show) {
          headerSlot {
            leaf("conditional-header") {}
          }
        }
      }
      ms.headerNode.label shouldBe "conditional-header"
    }

    intercept[DslScopeException] {
      renderInto(root) {
        multiSlot {
          bodySlot {
            box("intervening-physical-host") {
              headerSlot {
                leaf("illegal") {}
              }
            }
          }
        }
      }
    }
  }
}
