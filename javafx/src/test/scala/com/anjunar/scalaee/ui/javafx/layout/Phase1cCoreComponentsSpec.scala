package com.anjunar.scalaee.ui.javafx.layout

import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.dsl.DslLayer.renderInto
import com.anjunar.scalaee.ui.javafx.dsl.LayoutConstraintsDsl.{gridPosition, hgrow, leftAnchor, margin, topAnchor, vgrow}
import com.anjunar.scalaee.ui.javafx.dsl.LayoutDsl.{alignment, hgap, orientation, spacing, vgap}
import com.anjunar.scalaee.ui.javafx.fx.FxObservables.{boolProp, doubleProp, stringProp}
import com.anjunar.scalaee.ui.javafx.graphics.Canvas.{canvas, draw}
import com.anjunar.scalaee.ui.javafx.graphics.Circle.{circle, radius}
import com.anjunar.scalaee.ui.javafx.graphics.ImageView.{fitWidth, imageView}
import com.anjunar.scalaee.ui.javafx.graphics.Rectangle.rectangle
import com.anjunar.scalaee.ui.javafx.graphics.SVGPath.svgPath
import com.anjunar.scalaee.ui.javafx.graphics.ShapeDsl.{fill, stroke, strokeWidth}
import com.anjunar.scalaee.ui.javafx.graphics.Text.text
import com.anjunar.scalaee.ui.javafx.graphics.TextFlow.textFlow
import com.anjunar.scalaee.ui.javafx.layout.AnchorPane.anchorPane
import com.anjunar.scalaee.ui.javafx.layout.BorderPane.{borderPane, bottom, center, left, right, top}
import com.anjunar.scalaee.ui.javafx.layout.FlowPane.flowPane
import com.anjunar.scalaee.ui.javafx.layout.GridPane.{columnConstraints, gridPane, rowConstraints}
import com.anjunar.scalaee.ui.javafx.layout.Group.group
import com.anjunar.scalaee.ui.javafx.layout.HBox.hbox
import com.anjunar.scalaee.ui.javafx.layout.Pane.pane
import com.anjunar.scalaee.ui.javafx.layout.Region.region
import com.anjunar.scalaee.ui.javafx.layout.StackPane.stackPane
import com.anjunar.scalaee.ui.javafx.layout.TilePane.{prefColumns, tilePane}
import com.anjunar.scalaee.ui.javafx.layout.VBox.vbox
import com.anjunar.scalaee.ui.javafx.stage.SceneComponent
import com.anjunar.scalaee.ui.javafx.statement.Condition.when
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.{assertCollectable, forceCssAndLayout, runOnFxAndWait}
import java.lang.ref.WeakReference
import javafx.geometry.{Insets, Orientation, Pos}
import javafx.scene.image.WritableImage
import javafx.scene.layout.{ColumnConstraints, Priority, RowConstraints}
import javafx.scene.paint.Color
import javafx.stage.Stage
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class Phase1cCoreComponentsSpec extends AnyFlatSpec with Matchers {

  "Core layouts and graphics" should "compose, layout, react, and dispose cleanly on OpenJFX 25" in {
    var weakBorderPane: WeakReference[BorderPane] = null

    runOnFxAndWait() {
      val showSidebar = boolProp(true)
      val dynTitle    = stringProp("Hello Core")
      val dynRadius   = doubleProp(12.0)

      val stage = new Stage()
      val stageComp = FxRuntime.mountRootStage(stage, "Core Spec", 640, 480, show = false) {
        new VBox
      }
      val sceneComp = stageComp.children.head.asInstanceOf[SceneComponent]
      val root      = sceneComp.children.head.asInstanceOf[VBox]

      var bp: BorderPane     = null
      var gp: GridPane       = null
      var txt: com.anjunar.scalaee.ui.javafx.graphics.Text = null
      var circ: com.anjunar.scalaee.ui.javafx.graphics.Circle = null

      renderInto(root) {
        spacing = 8

        bp = borderPane {
          vgrow = Priority.ALWAYS
          top {
            hbox {
              spacing = 6
              alignment = Pos.CENTER_LEFT
              txt = text(dynTitle) {
                fill = Color.DARKBLUE
              }
              region { hgrow = Priority.ALWAYS }
            }
          }
          left {
            when(showSidebar) {
              vbox {
                margin = Insets(4)
                text("Sidebar") {}
              }
            }
          }
          center {
            gp = gridPane {
              hgap = 4
              vgap = 4
              columnConstraints(new ColumnConstraints(100), new ColumnConstraints(120))
              rowConstraints(new RowConstraints(30))

              stackPane {
                gridPosition(column = 0, row = 0)
                rectangle(80, 24) {
                  fill = Color.LIGHTGRAY
                  stroke = Color.BLACK
                  strokeWidth = 1.0
                }
                circ = circle(8.0) {
                  radius = dynRadius
                  fill = Color.CORAL
                }
              }

              flowPane {
                gridPosition(column = 1, row = 0)
                orientation = Orientation.HORIZONTAL
                textFlow {
                  text("Part A ") {}
                  text("Part B") {}
                }
              }
            }
          }
          right {
            tilePane {
              prefColumns = 2
              svgPath("M0,0 L10,10") {}
              canvas(32, 32) {
                draw { gc =>
                  gc.setFill(Color.GREEN)
                  gc.fillRect(0, 0, 16, 16)
                }
              }
            }
          }
          bottom {
            anchorPane {
              val img = new WritableImage(16, 16)
              imageView(img) {
                topAnchor = 2.0
                leftAnchor = 4.0
                fitWidth = 16.0
              }
              group {
                pane {}
              }
            }
          }
        }
      }

      forceCssAndLayout(root.node)

      // Verify direct children without slot on BorderPane are rejected
      val directErr = intercept[IllegalArgumentException] {
        renderInto(bp) {
          text("unslotted") {}
        }
      }
      directErr.getMessage should include("BorderPane rejects direct children")

      // Verify reactive updates
      bp.node.getLeft should not be null
      showSidebar.set(false)
      bp.node.getLeft shouldBe null
      showSidebar.set(true)
      bp.node.getLeft should not be null

      dynTitle.set("Updated Title")
      txt.node.getText shouldBe "Updated Title"

      dynRadius.set(20.0)
      circ.node.getRadius shouldBe 20.0

      gp.node.getColumnConstraints.size() shouldBe 2
      gp.node.getRowConstraints.size() shouldBe 1

      weakBorderPane = new WeakReference(bp)
      bp = null
      gp = null
      txt = null
      circ = null

      Runtime.unmount(stageComp)
    }

    assertCollectable(weakBorderPane)
  }
}
