package com.anjunar.scalaee.ui.javafx.input

import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.javafx.dsl.EventDsl.{onSceneKeyFilter, sceneModifiers}
import com.anjunar.scalaee.ui.javafx.layout.VBox
import com.anjunar.scalaee.ui.javafx.stage.StageComponent
import com.anjunar.scalaee.ui.javafx.stage.StageComponent.{bindStageHeight, bindStageMaximized, bindStageWidth, bindStageX, bindStageY}
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.runOnFxAndWait
import javafx.beans.property.{SimpleBooleanProperty, SimpleDoubleProperty}
import javafx.beans.value.ObservableValue
import javafx.event.Event
import javafx.scene.input.{KeyCode, KeyEvent}
import javafx.stage.Stage
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class KeyboardAndStageGeometrySpec extends AnyFlatSpec with Matchers {

  "KeyChord" should "parse, format, round-trip, and match JavaFX KeyEvents" in {
    val samples = Seq(
      "F5"           -> KeyChord(KeyCode.F5),
      "Shift+F5"     -> KeyChord(KeyCode.F5, KeyModifiers.Shift),
      "Ctrl+Shift+F" -> KeyChord(KeyCode.F, KeyModifiers(ctrl = true, shift = true)),
      "Alt+Enter"    -> KeyChord(KeyCode.ENTER, KeyModifiers.Alt),
      "Ctrl+\\"      -> KeyChord(KeyCode.BACK_SLASH, KeyModifiers.Ctrl),
      "Ctrl+."       -> KeyChord(KeyCode.PERIOD, KeyModifiers.Ctrl),
      "Ctrl+`"       -> KeyChord(KeyCode.BACK_QUOTE, KeyModifiers.Ctrl),
      "*"            -> KeyChord(KeyCode.MULTIPLY),
      "Backspace"    -> KeyChord(KeyCode.BACK_SPACE)
    )

    samples.foreach { case (spec, expected) =>
      val parsed = KeyChord.parse(spec)
      parsed shouldBe Right(expected)
      val formatted = parsed.toOption.get.format
      KeyChord.parse(formatted) shouldBe Right(expected)
    }

    KeyChord.parse("") shouldBe a[Left[?, ?]]
    KeyChord.parse("Ctrl+UnknownKey") shouldBe a[Left[?, ?]]

    val evt = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.F5, true, false, false, false)
    KeyChord.fromEvent(evt) shouldBe Some(KeyChord(KeyCode.F5, KeyModifiers.Shift))

    val modOnly =
      new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.CONTROL, false, true, false, false)
    KeyChord.fromEvent(modOnly) shouldBe None
  }

  "Scene key filters and modifiers" should "capture keys, track modifiers, and clean up on unmount" in {
    runOnFxAndWait() {
      var modifiersObs: ObservableValue[KeyModifiers] = null
      var intercepted                                 = 0
      val root                                        = new VBox
      val stage                                       = new Stage
      val stageComp = FxRuntime.mountRootStage(stage, "Keyboard test", 400, 300, show = false)(root)
      try {
        var seenByEarlierFilter: KeyModifiers = null
        com.anjunar.scalaee.ui.dsl.DslLayer.renderInto(root) {
          // A scene filter registered first (a keymap that may open a modal dialog) must already
          // see the modifiers of the key it handles.
          onSceneKeyFilter { _ => seenByEarlierFilter = modifiersObs.getValue }
          modifiersObs = sceneModifiers
          onSceneKeyFilter { evt =>
            if (evt.getCode == KeyCode.F5) {
              intercepted += 1
              evt.consume()
            }
          }
        }

        val scene = stage.getScene
        Event.fireEvent(
          root.node,
          new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ALT, false, false, true, false)
        )
        modifiersObs.getValue shouldBe KeyModifiers.Alt
        seenByEarlierFilter shouldBe KeyModifiers.Alt

        Event.fireEvent(
          root.node,
          new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.F5, false, false, false, false)
        )
        modifiersObs.getValue shouldBe KeyModifiers.None
        intercepted shouldBe 1

        Runtime.unmount(root)
        Event.fireEvent(
          scene.getRoot,
          new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.F5, false, false, false, false)
        )
        intercepted shouldBe 1
      } finally Runtime.unmount(stageComp)
    }
  }

  "StageComponent geometry bindings" should "synchronize position, size, and maximized state two-way" in {
    runOnFxAndWait() {
      val xProp   = new SimpleDoubleProperty(140.0)
      val yProp   = new SimpleDoubleProperty(90.0)
      val wProp   = new SimpleDoubleProperty(820.0)
      val hProp   = new SimpleDoubleProperty(540.0)
      val maxProp = new SimpleBooleanProperty(false)

      val root      = new VBox
      val stage     = new Stage
      val stageComp = FxRuntime.mountRootStage(stage, "Geometry test", 400, 300, show = false)(root)
      try {
        com.anjunar.scalaee.ui.dsl.DslLayer.renderInto(stageComp) {
          bindStageX(xProp)
          bindStageY(yProp)
          bindStageWidth(wProp)
          bindStageHeight(hProp)
          bindStageMaximized(maxProp)
        }

        stage.getX shouldBe 140.0
        stage.getY shouldBe 90.0
        stage.getWidth shouldBe 820.0
        stage.getHeight shouldBe 540.0
        stage.isMaximized shouldBe false

        stage.setX(210.0)
        stage.setWidth(960.0)
        xProp.get() shouldBe 210.0
        wProp.get() shouldBe 960.0

        wProp.set(1024.0)
        stage.getWidth shouldBe 1024.0
      } finally Runtime.unmount(stageComp)
    }
  }
}
