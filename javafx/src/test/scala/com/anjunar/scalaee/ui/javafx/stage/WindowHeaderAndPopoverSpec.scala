package com.anjunar.scalaee.ui.javafx.stage

import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.dsl.DslLayer.renderInto
import com.anjunar.scalaee.ui.javafx.layout.Region.region
import com.anjunar.scalaee.ui.javafx.layout.VBox
import com.anjunar.scalaee.ui.javafx.layout.VBox.vbox
import com.anjunar.scalaee.ui.javafx.stage.PopoverComponent.popover
import com.anjunar.scalaee.ui.javafx.stage.WindowHeader.{headerCenter, headerEnd, headerStart, windowHeader}
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.{assertCollectable, forceCssAndLayout, runOnFxAndWait}
import java.lang.ref.WeakReference
import javafx.css.PseudoClass
import javafx.geometry.{HorizontalDirection, Pos}

import javafx.scene.layout as jfxl
import javafx.stage.{Stage, StageStyle}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.annotation.nowarn

@nowarn("cat=deprecation")
class WindowHeaderAndPopoverSpec extends AnyFlatSpec with Matchers {

  private def pseudo(node: javafx.scene.Node, name: String): Boolean =
    node.getPseudoClassStates.contains(PseudoClass.getPseudoClass(name))

  "WindowHeaderLayout" should "pick the layout of the running operating system" in {
    WindowHeaderLayout.forOs("Windows 11") shouldBe WindowHeaderLayout.Windows
    WindowHeaderLayout.forOs("Mac OS X") shouldBe WindowHeaderLayout.MacOS
    WindowHeaderLayout.forOs("Linux") shouldBe WindowHeaderLayout.Linux
    WindowHeaderLayout.MacOS.systemButtons shouldBe HorizontalDirection.LEFT
    WindowHeaderLayout.Windows.systemButtons shouldBe HorizontalDirection.RIGHT
  }

  "WindowHeader" should "replace the native title bar with exchangeable sections" in {
    var weakHeader: WeakReference[WindowHeader] = null

    runOnFxAndWait() {
      WindowHeaderBar.nativeAvailable shouldBe true
      WindowHeaderBar.stageStyle shouldBe StageStyle.EXTENDED

      val stage = new Stage()
      val stageComp = FxRuntime.mountRootStage(stage, "Header Spec", 480, 240, show = false, stageStyle = WindowHeaderBar.stageStyle) {
        new VBox
      }
      stage.getStyle shouldBe StageStyle.EXTENDED
      val root = stageComp.children.head.children.head.asInstanceOf[VBox]

      var header: WindowHeader = null
      renderInto(root) {
        header = windowHeader(WindowHeaderLayout.Windows) {
          headerStart { region { () } }
          headerCenter { region { () } }
          headerEnd {
            region { () }
            region { () }
          }
        }
      }

      val bar = header.node
      bar.native shouldBe true
      bar.getChildren.get(0) shouldBe a[jfxl.HeaderBar]
      bar.start.getChildren.size shouldBe 1
      bar.center.getChildren.size shouldBe 1
      bar.end.getChildren.size shouldBe 2
      bar.center.getAlignment shouldBe Pos.CENTER_LEFT
      jfxl.HeaderBar.getDragType(bar.start) shouldBe jfxl.HeaderDragType.DRAGGABLE
      pseudo(bar, "windows") shouldBe true
      pseudo(bar, "system-right") shouldBe true

      bar.setMinHeight(40)
      jfxl.HeaderBar.getPrefButtonHeight(stage) shouldBe 40.0
      bar.prefHeight(-1) should be >= 40.0

      val err = intercept[IllegalArgumentException] {
        renderInto(header)(region { () })
      }
      err.getMessage should include("headerStart")

      val mac = new WindowHeaderBar(WindowHeaderLayout.MacOS)
      mac.center.getAlignment shouldBe Pos.CENTER
      pseudo(mac, "macos") shouldBe true
      pseudo(mac, "system-left") shouldBe true

      weakHeader = new WeakReference(header)
      Runtime.unmount(stageComp)
    }

    assertCollectable(weakHeader)
  }

  it should "fall back to an ordinary bar without JavaFX preview features" in {
    runOnFxAndWait() {
      System.setProperty("javafx.enablePreview", "false")
      try {
        WindowHeaderBar.stageStyle shouldBe StageStyle.DECORATED
        val bar = new WindowHeaderBar(WindowHeaderLayout.Linux)
        bar.native shouldBe false
        bar.getChildren.get(0) shouldBe a[jfxl.BorderPane]
        forceCssAndLayout(bar)
      } finally System.setProperty("javafx.enablePreview", "true")
    }
  }

  "Popover" should "anchor below its node, mark the anchor and close on hide" in {
    var weakPopover: WeakReference[PopoverComponent] = null

    runOnFxAndWait() {
      val stage = new Stage()
      stage.setX(120)
      stage.setY(120)
      val stageComp = FxRuntime.mountRootStage(stage, "Popover Spec", 320, 200) {
        new VBox
      }
      val root   = stageComp.children.head.children.head.asInstanceOf[VBox]
      val anchor = new jfxl.Pane(); anchor.setPrefSize(80, 28)
      root.node.getChildren.add(anchor)
      forceCssAndLayout(root.node)

      var pop: PopoverComponent = null
      renderInto(root) {
        pop = popover() {
          vbox { box ?=> box.node.setPrefSize(160, 90) }
        }
      }
      val window = pop.popover
      window.surface.getChildren.size shouldBe 1
      window.surface.getStyleClass should contain("popover")

      window.toggle(anchor)
      window.isShowing shouldBe true
      pseudo(anchor, "showing") shouldBe true
      val bounds = anchor.localToScreen(anchor.getBoundsInLocal)
      math.abs(window.surface.localToScreen(0, 0).getY - (bounds.getMaxY + window.gap)) should be < 1.0
      math.abs(window.surface.localToScreen(0, 0).getX - bounds.getMinX) should be < 1.0

      window.toggle(anchor)
      window.isShowing shouldBe false
      pseudo(anchor, "showing") shouldBe false

      window.showAt(anchor)
      weakPopover = new WeakReference(pop)
      Runtime.unmount(stageComp)
      window.isShowing shouldBe false
    }

    assertCollectable(weakPopover)
  }
}
