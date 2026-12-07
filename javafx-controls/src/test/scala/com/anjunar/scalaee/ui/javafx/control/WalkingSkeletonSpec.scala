package com.anjunar.scalaee.ui.javafx.control

import com.anjunar.scalaee.ui.component.{AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.i18n.i18n
import com.anjunar.scalaee.ui.javafx.control.ControlDsl.{graphic, promptText, tooltipText}
import com.anjunar.scalaee.ui.javafx.control.button.Button.button
import com.anjunar.scalaee.ui.javafx.control.container.ToolBar.toolBar
import com.anjunar.scalaee.ui.javafx.control.text.Label.label
import com.anjunar.scalaee.ui.javafx.control.text.TextField.textField
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.javafx.dsl.EventDsl.onAction
import com.anjunar.scalaee.ui.javafx.dsl.LayoutDsl.{alignment, spacing}
import com.anjunar.scalaee.ui.javafx.dsl.NodeDsl.disable
import com.anjunar.scalaee.ui.javafx.dsl.RegionDsl.padding
import com.anjunar.scalaee.ui.javafx.dsl.StyleClassDsl.classes
import com.anjunar.scalaee.ui.javafx.dsl.StyleDsl.*
import com.anjunar.scalaee.ui.javafx.fx.FxObservables.stringProp
import com.anjunar.scalaee.ui.javafx.graphics.Circle.circle
import com.anjunar.scalaee.ui.javafx.layout.BorderPane.{borderPane, center, top}
import com.anjunar.scalaee.ui.javafx.layout.HBox.hbox
import com.anjunar.scalaee.ui.javafx.layout.VBox.vbox
import com.anjunar.scalaee.ui.javafx.statement.Condition.when
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.{assertCollectable, forceCssAndLayout, runOnFxAndWait}
import java.lang.ref.WeakReference
import javafx.beans.property.SimpleObjectProperty
import javafx.geometry.{Insets, Pos}
import javafx.stage.Stage
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class WalkingSkeletonSpec extends AnyFlatSpec with Matchers {

  "Phase 2a Walking Skeleton (CounterApp)" should "compose, react to actions, preserve Modena classes, and GC cleanly" in {
    var weakApp: WeakReference[AbstractCustomComponent] = null

    runOnFxAndWait() {
      val nameProp  = stringProp("Ada")
      val count     = new SimpleObjectProperty[Int](0)
      var incBtn: com.anjunar.scalaee.ui.javafx.control.button.Button   = null
      var resetBtn: com.anjunar.scalaee.ui.javafx.control.button.Button = null
      var countLbl: com.anjunar.scalaee.ui.javafx.control.text.Label    = null
      var tf: com.anjunar.scalaee.ui.javafx.control.text.TextField      = null
      var outerBox: com.anjunar.scalaee.ui.javafx.layout.VBox      = null
      var innerRow: com.anjunar.scalaee.ui.javafx.layout.HBox      = null

      final class CounterApp extends AbstractCustomComponent {
        override def compose(): Unit =
          render(this) {
            borderPane {
              top {
                toolBar {
                  label(i18n"Counter Demo") { classes = Seq("app-title") }
                }
              }
              center {
                outerBox = vbox {
                  spacing = 12
                  padding = Insets(24)
                  alignment = Pos.CENTER

                  tf = textField(nameProp) {
                    promptText = i18n"Enter name"
                    tooltipText = i18n"User name input"
                  }

                  countLbl = label(count.map(v => s"Count: $v")) {
                    style { fontSize = "18px" }
                    graphic {
                      circle(4.0) {}
                    }
                  }

                  innerRow = hbox {
                    spacing = 8 // innermost component: this HBox, NOT outer VBox!
                    alignment = Pos.CENTER
                    incBtn = button(i18n"Increment") {
                      onAction { _ => count.set(count.get + 1) }
                    }
                    resetBtn = button(i18n"Reset") {
                      disable = count.map(_ == 0)
                      onAction { _ => count.set(0) }
                    }
                  }

                  when(count.map(_ >= 3)) {
                    label(i18n"Reached three!") {
                      classes = Seq("badge", "badge--success")
                    }
                  }
                }
              }
            }
          }
      }

      val app       = new CounterApp
      val stage     = new Stage()
      val stageComp = FxRuntime.mountRootStage(stage, "Counter", 480, 320, show = false)(app)

      forceCssAndLayout(outerBox.node)

      // Innermost rule verified on real VBox + HBox!
      outerBox.node.getSpacing shouldBe 12.0
      innerRow.node.getSpacing shouldBe 8.0

      // Native Modena style classes preserved!
      incBtn.node.getStyleClass should contain("button")
      countLbl.node.getStyleClass should contain("label")
      countLbl.node.getGraphic should not be null

      // Bidirectional textField binding
      tf.node.getText shouldBe "Ada"
      tf.node.setText("Grace")
      nameProp.get() shouldBe "Grace"

      // Initial state: Reset disabled, badge absent
      resetBtn.node.isDisable shouldBe true
      outerBox.node.getChildren.size() shouldBe 3

      // Fire button actions!
      incBtn.node.fire()
      incBtn.node.fire()
      incBtn.node.fire()
      count.get() shouldBe 3
      countLbl.node.getText shouldBe "Count: 3"
      resetBtn.node.isDisable shouldBe false
      outerBox.node.getChildren.size() shouldBe 4 // conditional badge mounted!

      resetBtn.node.fire()
      count.get() shouldBe 0
      resetBtn.node.isDisable shouldBe true
      outerBox.node.getChildren.size() shouldBe 3 // conditional badge unmounted!

      weakApp = new WeakReference(app)
      incBtn = null
      resetBtn = null
      countLbl = null
      tf = null
      outerBox = null
      innerRow = null

      Runtime.unmount(stageComp)
    }

    assertCollectable(weakApp)
  }
}
