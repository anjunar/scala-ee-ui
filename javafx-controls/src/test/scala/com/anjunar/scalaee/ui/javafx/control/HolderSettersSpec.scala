package com.anjunar.scalaee.ui.javafx.control

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.javafx.control.button.Button.button
import com.anjunar.scalaee.ui.javafx.control.button.CheckBox.checkBox
import com.anjunar.scalaee.ui.javafx.control.text.TextField.{prefColumnCount, textField}
import com.anjunar.scalaee.ui.javafx.dsl.LayoutDsl.spacing
import com.anjunar.scalaee.ui.javafx.dsl.NodeDsl.{disable, visible}
import com.anjunar.scalaee.ui.javafx.dsl.PseudoClassDsl.pseudoClass
import com.anjunar.scalaee.ui.javafx.dsl.StyleClassDsl.classIf
import com.anjunar.scalaee.ui.javafx.layout.VBox
import com.anjunar.scalaee.ui.javafx.layout.VBox.vbox
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.runOnFxAndWait
import javafx.css.PseudoClass
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** A setter of the JavaFX DSL takes a value, a holder of Scala EE Property or a JavaFX observable (13.2), and a control
  * that binds at its creation takes a holder as it takes a JavaFX property. UI8 found the Boolean, Double and Int setters
  * bounded to JavaFX's `Observable`, so a holder did not compile although its source was given; the sample's JavaFX view
  * (sample/javafx) was the first to set one.
  */
class HolderSettersSpec extends AnyFlatSpec with Matchers {

  "A Boolean, Double or Int setter" should "follow a holder, and stop when its component is unmounted" in {
    runOnFxAndWait() {
      val root    = FxRuntime.mountRoot(new VBox)
      given VBox  = root
      val off     = Property(true)
      val shown   = Property(false)
      val marked  = Property(false)
      val gap     = Property(4.0)
      val columns = Property(10)

      var box: VBox = null
      val btn = {
        box = vbox {
          spacing = gap
        }
        button("Save") {
          disable = off
          visible = shown
          pseudoClass("marked", marked)
          classIf("is-marked", marked)
        }
      }
      val field = textField(Property("")) { prefColumnCount = columns }

      btn.node.isDisable shouldBe true
      btn.node.isVisible shouldBe false
      btn.node.getPseudoClassStates.contains(PseudoClass.getPseudoClass("marked")) shouldBe false
      btn.node.getStyleClass should not contain "is-marked"
      box.node.getSpacing shouldBe 4.0
      field.node.getPrefColumnCount shouldBe 10

      off.set(false)
      shown.set(true)
      marked.set(true)
      gap.set(12.0)
      columns.set(24)

      btn.node.isDisable shouldBe false
      btn.node.isVisible shouldBe true
      btn.node.getPseudoClassStates.contains(PseudoClass.getPseudoClass("marked")) shouldBe true
      btn.node.getStyleClass should contain("is-marked")
      box.node.getSpacing shouldBe 12.0
      field.node.getPrefColumnCount shouldBe 24

      val node = btn.node
      Runtime.unmount(btn)
      off.set(true)
      node.isDisable shouldBe false

      Runtime.unmount(root)
    }
  }

  "textField and checkBox" should "bind a holder both ways, as they bind a JavaFX property" in {
    runOnFxAndWait() {
      val root   = FxRuntime.mountRoot(new VBox)
      given VBox = root
      val title  = Property("Ada")
      val done   = Property(false)

      val field = textField(title) {}
      val box   = checkBox("Done", done) {}

      field.node.getText shouldBe "Ada"
      field.node.setText("Grace")
      title.get shouldBe "Grace"
      title.set("")
      field.node.getText shouldBe ""

      box.node.isSelected shouldBe false
      box.node.setSelected(true)
      done.get shouldBe true
      done.set(false)
      box.node.isSelected shouldBe false

      Runtime.unmount(root)
    }
  }
}
