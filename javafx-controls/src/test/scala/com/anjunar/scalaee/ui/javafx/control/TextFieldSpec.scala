package com.anjunar.scalaee.ui.javafx.control

import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.javafx.control.text.TextField.{keepEndVisible, textField}
import com.anjunar.scalaee.ui.javafx.layout.VBox
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.runOnFxAndWait
import javafx.beans.property.SimpleStringProperty
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class TextFieldSpec extends AnyFlatSpec with Matchers {

  "keepEndVisible" should "keep the caret of an unfocused field at the end of its text" in {
    runOnFxAndWait() {
      val root   = FxRuntime.mountRoot(new VBox)
      given VBox = root
      try {
        val path  = new SimpleStringProperty("C:\\Users")
        val field = textField(path) { keepEndVisible }
        val node  = field.node
        node.getCaretPosition shouldBe "C:\\Users".length

        path.set("C:\\Users\\someone\\Documents\\Projects")
        node.getCaretPosition shouldBe path.get.length

        node.positionCaret(0)
        node.getCaretPosition shouldBe path.get.length

        Runtime.unmount(field)
        node.positionCaret(0)
        node.getCaretPosition shouldBe 0
      } finally Runtime.unmount(root)
    }
  }
}
