package com.anjunar.scalaee.ui.javafx.stage

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.javafx.component.{FxRuntime, NodeComponent, PaneComponent}
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, renderInto}
import com.anjunar.scalaee.ui.javafx.dsl.EventDsl.{onClick, onSceneKeyPressed}
import com.anjunar.scalaee.ui.javafx.dsl.LayoutConstraintsDsl.{margin, vgrow}
import com.anjunar.scalaee.ui.javafx.dsl.NodeDsl.{configure, disable, id, visibleAndManaged}
import com.anjunar.scalaee.ui.javafx.dsl.PseudoClassDsl.pseudoClass
import com.anjunar.scalaee.ui.javafx.dsl.RegionDsl.{padding, prefWidth}
import com.anjunar.scalaee.ui.javafx.dsl.StyleClassDsl.{addClass, classIf, classes}
import com.anjunar.scalaee.ui.javafx.dsl.StyleDsl.*
import com.anjunar.scalaee.ui.javafx.fx.FxObservables.{boolProp, stringProp}
import com.anjunar.scalaee.ui.javafx.stage.PopupComponent.popup
import com.anjunar.scalaee.ui.javafx.stage.SceneComponent.{scene, stylesheets}
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.{assertCollectable, forceCssAndLayout, runOnFxAndWait}
import java.lang.ref.WeakReference
import javafx.css.PseudoClass
import javafx.geometry.Insets
import javafx.scene.{Node, canvas as jfxcv, layout as jfxl}
import javafx.scene.input.{KeyCode, KeyEvent, MouseButton, MouseEvent}
import javafx.scene.layout.Priority
import javafx.stage.Stage
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class Phase1bFxBridgeSpec extends AnyFlatSpec with Matchers {

  private final class SampleVBox extends PaneComponent[jfxl.VBox] {
    override protected def createNode(): jfxl.VBox = {
      val v = new jfxl.VBox()
      v.getStyleClass.add("native-modena-vbox")
      v
    }
    override private[ui] def applyChildMargin(child: Node, m: Option[Insets]): Unit =
      jfxl.VBox.setMargin(child, m.orNull)
  }

  private final class SampleHBox extends PaneComponent[jfxl.HBox] {
    override protected def createNode(): jfxl.HBox = new jfxl.HBox()
    override private[ui] def applyChildMargin(child: Node, m: Option[Insets]): Unit =
      jfxl.HBox.setMargin(child, m.orNull)
  }

  private final class SampleLeafCanvas extends NodeComponent[jfxcv.Canvas] {
    override protected def createNode(): jfxcv.Canvas = new jfxcv.Canvas(40, 40)
  }

  "StyleClassDsl, PseudoClassDsl, and StyleDsl" should "preserve native classes, batch setStyle calls, and bind pseudo-classes" in {
    runOnFxAndWait() {
      val active    = boolProp(false)
      val textColor = stringProp("#112233")
      var styleSets = 0

      val box = FxRuntime.mountRoot(new SampleVBox)
      box.node.styleProperty().addListener((_, _, _) => styleSets += 1)

      renderInto(box) {
        addClass("component-base")
        classes = "user-a user-b"
        classIf("is-active", active)
        pseudoClass("selected", active)

        style {
          backgroundColor = "#ffffff"
          fontSize = "16px"
          textFill = textColor
        }
      }

      // Native Modena class must still be untouched!
      box.node.getStyleClass should contain allOf ("native-modena-vbox", "component-base", "user-a", "user-b")
      box.node.getStyleClass should not contain "is-active"
      box.node.getPseudoClassStates should not contain PseudoClass.getPseudoClass("selected")

      // Multiple assignments inside `style { ... }` MUST produce exactly ONE setStyle call!
      styleSets shouldBe 1
      box.node.getStyle shouldBe "-fx-background-color: #ffffff; -fx-font-size: 16px; -fx-text-fill: #112233;"

      // Replacing user classes keeps native + base classes intact
      renderInto(box) {
        classes = Seq("user-c")
      }
      box.node.getStyleClass should contain allOf ("native-modena-vbox", "component-base", "user-c")
      box.node.getStyleClass should not contain "user-a"

      // Reactive toggle + reactive inline style update
      active.set(true)
      textColor.set("#445566")
      box.node.getStyleClass should contain("is-active")
      box.node.getPseudoClassStates should contain(PseudoClass.getPseudoClass("selected"))
      styleSets shouldBe 2
      box.node.getStyle should include("-fx-text-fill: #445566;")

      Runtime.unmount(box)
    }
  }

  "NodeDsl, RegionDsl, EventDsl, and margin" should "apply typed properties, leave setOn... slots empty, and re-resolve margin on move" in {
    runOnFxAndWait() {
      val show      = boolProp(true)
      var clicked   = 0
      var sceneKeys = 0

      val stage = new Stage()
      val stageComp = FxRuntime.mountRootStage(stage, "Bridge Test", 300, 200, show = false) {
        val rootBox = new SampleVBox
        rootBox
      }
      val sceneComp = stageComp.children.head.asInstanceOf[SceneComponent]
      val rootBox   = sceneComp.children.head.asInstanceOf[SampleVBox]

      var vboxChild: SampleVBox = null
      var hboxDest: SampleHBox  = null

      renderInto(rootBox) {
        padding = Insets(10)
        prefWidth = 280

        vboxChild = child(new SampleVBox) {
          id = "movable-child"
          visibleAndManaged = show
          disable = false
          margin = Insets(6)
          vgrow = Priority.ALWAYS

          // Typed configure escape hatch infers `jfxl.VBox` directly!
          configure { rawVBox =>
            rawVBox.setFillWidth(false)
          }

          onClick { _ => clicked += 1 }
          onSceneKeyPressed { e =>
            if (e.getCode == KeyCode.ESCAPE) sceneKeys += 1
          }
        }

        hboxDest = child(new SampleHBox) {}
      }

      forceCssAndLayout(rootBox.node)
      vboxChild.node.isFillWidth shouldBe false
      jfxl.VBox.getMargin(vboxChild.node) shouldBe Insets(6)
      jfxl.HBox.getMargin(vboxChild.node) shouldBe null

      // EventDsl NEVER occupies setOnMouseClicked!
      vboxChild.node.getOnMouseClicked shouldBe null

      // Fire synthetic mouse click & scene key press
      vboxChild.node.fireEvent(
        new MouseEvent(
          MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
          false, false, false, false, true, false, false, true, false, false, null
        )
      )
      clicked shouldBe 1

      sceneComp.scene.getRoot.fireEvent(
        new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false)
      )
      sceneKeys shouldBe 1

      // visibleAndManaged syncs both visible and managed
      show.set(false)
      vboxChild.node.isVisible shouldBe false
      vboxChild.node.isManaged shouldBe false

      // Moving `vboxChild` into `hboxDest` clears VBox margin and applies HBox margin!
      Runtime.move(vboxChild, hboxDest, 0)
      jfxl.VBox.getMargin(vboxChild.node) shouldBe null
      jfxl.HBox.getMargin(vboxChild.node) shouldBe Insets(6)

      Runtime.unmount(stageComp)
    }
  }

  "FxThreadGuard" should "reject scene-attached node mutations from a non-FX thread" in {
    val stageComp = runOnFxAndWait() {
      val st = new Stage()
      FxRuntime.mountRootStage(st, "Guard Test", 200, 150, show = false)(new SampleVBox)
    }
    val sceneComp = stageComp.children.head.asInstanceOf[SceneComponent]
    val rootBox   = sceneComp.children.head.asInstanceOf[SampleVBox]

    // Calling from the test thread (NOT the FX thread) while attached to a Scene MUST fail fast!
    val error = intercept[IllegalStateException] {
      renderInto(rootBox) {
        id = "illegal-off-thread-mutation"
      }
    }
    error.getMessage should include("FX Application Thread")

    runOnFxAndWait() {
      Runtime.unmount(stageComp)
    }
  }

  "SceneComponent, PopupComponent, and FxRuntime.openStage" should "reject leaf roots, inherit stylesheets, and be GC-collectable on unmount" in {
    var weakSecondaryStage: WeakReference[StageComponent] = null
    var weakPopup: WeakReference[PopupComponent]          = null

    val primaryStageComp = runOnFxAndWait() {
      // 1. Leaf node (Canvas) directly inside SceneComponent must fail with clear message
      val testSt = new Stage()
      val badErr = intercept[IllegalArgumentException] {
        FxRuntime.mountRootStage(testSt, "Bad Root", show = false)(new SampleLeafCanvas)
      }
      badErr.getMessage should include("javafx.scene.Parent")

      // 2. Valid root stage with stylesheets + secondary openStage + popup
      val rootSt = new Stage()
      val mountedStage = FxRuntime.mountRootStage(
        rootSt,
        "Main Window",
        stylesheets = Seq("data:text/css,.root { -fx-font-size: 14px; }"),
        show = false
      )(new SampleVBox)

      val mainScene = mountedStage.children.head.asInstanceOf[SceneComponent]
      val mainRoot  = mainScene.children.head.asInstanceOf[SampleVBox]
      val service = Context.create[String]("window-service")

      renderInto(mainRoot) {
        service.provide("main window")
        val childStage = FxRuntime.openStage(
          title = "Child Window",
          show = false
        ) {
          child(new SampleVBox) { service.inject shouldBe Some("main window") }
        }
        val childScene = childStage.children.head.asInstanceOf[SceneComponent]
        childScene.scene.getStylesheets should contain("data:text/css,.root { -fx-font-size: 14px; }")

        // Live stylesheet update on parent scene propagates to child stage scene!
        mainScene.stylesheetsProperty.add("data:text/css,.custom { -fx-opacity: 0.9; }")
        childScene.scene.getStylesheets should contain("data:text/css,.custom { -fx-opacity: 0.9; }")

        val pop = popup {
          child(new SampleVBox) {}
        }

        weakSecondaryStage = new WeakReference(childStage)
        weakPopup = new WeakReference(pop)
      }

      // Unmounting rootBox's stage unmounts both Detached Children (childStage & popup)
      Runtime.unmount(mountedStage)
      mountedStage.isDisposed shouldBe true
      mountedStage
    }

    assertCollectable(weakSecondaryStage, weakPopup)
    primaryStageComp.isDisposed shouldBe true
  }
}
