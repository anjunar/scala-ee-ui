package com.anjunar.scalaee.ui.javafx.control

import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.javafx.control.button.Segmented.{segment, segmented}
import com.anjunar.scalaee.ui.javafx.control.button.SegmentedBar
import com.anjunar.scalaee.ui.javafx.layout.VBox
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.{assertCollectable, runOnFxAndWait}
import java.lang.ref.WeakReference
import javafx.beans.property.SimpleObjectProperty
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class SegmentedSpec extends AnyFlatSpec with Matchers {

  "SegmentedBar" should "keep exactly one segment selected and follow its value" in {
    runOnFxAndWait() {
      val bar = new SegmentedBar[String]
      bar.value.set("glob")
      val glob  = bar.add("glob", "Glob")
      val regex = bar.add("regex", "Regex")

      bar.getStyleClass should contain("segmented-bar")
      glob.getStyleClass should contain("segment")
      glob.isSelected shouldBe true

      regex.fire()
      bar.value.get shouldBe "regex"
      glob.isSelected shouldBe false

      // Clicking the selected segment keeps the choice.
      regex.fire()
      regex.isSelected shouldBe true
      bar.value.get shouldBe "regex"

      bar.value.set("glob")
      glob.isSelected shouldBe true
      regex.isSelected shouldBe false

      bar.getChildren.remove(glob)
      glob.getToggleGroup shouldBe null
      bar.value.set("regex")
      regex.isSelected shouldBe true
    }
  }

  "segmented" should "bind its choice two-way and release the binding on unmount" in {
    var weakBar: WeakReference[SegmentedBar[String]] = null
    runOnFxAndWait() {
      val root   = FxRuntime.mountRoot(new VBox)
      given VBox = root
      val choice = new SimpleObjectProperty[String]("regex")
      val bar = segmented(choice) {
        segment("glob", "Glob")()
        segment("regex", "Regex")()
      }
      val Seq(glob, regex) = bar.node.segments
      regex.isSelected shouldBe true
      glob.getText shouldBe "Glob"

      glob.fire()
      choice.get shouldBe "glob"
      choice.set("regex")
      regex.isSelected shouldBe true

      weakBar = new WeakReference(bar.node)
      Runtime.unmount(root)
      choice.set("glob")
      regex.isSelected shouldBe true
    }
    assertCollectable(weakBar)
  }
}
