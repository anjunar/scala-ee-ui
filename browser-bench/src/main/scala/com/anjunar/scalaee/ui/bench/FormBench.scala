package com.anjunar.scalaee.ui.bench

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.ui.browser.UiBrowser
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.InputContainer.inputContainer
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.validation.constraints.{NotBlank, Size}
import org.scalajs.dom

import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** B-U5 on 2.0 (UI4): U0's form (u0/bench/browser-117/FormBench.scala) on Scala EE's forms. 50 `Property[String]`
  * fields, each with Validation's `@NotBlank` and `@Size(min = 2, max = 40)`, bound by name as in 1.1.7 and validated
  * live. The harness (u0/bench/tools/browser.mjs, label 20) types into one input and times the event until it returns:
  * the handler runs in a batch, which has delivered everything when the event returns.
  */
@reflect
final class FiftyFields {
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f00: Property[String] = Property("value 00")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f01: Property[String] = Property("value 01")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f02: Property[String] = Property("value 02")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f03: Property[String] = Property("value 03")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f04: Property[String] = Property("value 04")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f05: Property[String] = Property("value 05")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f06: Property[String] = Property("value 06")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f07: Property[String] = Property("value 07")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f08: Property[String] = Property("value 08")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f09: Property[String] = Property("value 09")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f10: Property[String] = Property("value 10")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f11: Property[String] = Property("value 11")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f12: Property[String] = Property("value 12")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f13: Property[String] = Property("value 13")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f14: Property[String] = Property("value 14")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f15: Property[String] = Property("value 15")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f16: Property[String] = Property("value 16")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f17: Property[String] = Property("value 17")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f18: Property[String] = Property("value 18")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f19: Property[String] = Property("value 19")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f20: Property[String] = Property("value 20")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f21: Property[String] = Property("value 21")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f22: Property[String] = Property("value 22")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f23: Property[String] = Property("value 23")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f24: Property[String] = Property("value 24")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f25: Property[String] = Property("value 25")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f26: Property[String] = Property("value 26")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f27: Property[String] = Property("value 27")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f28: Property[String] = Property("value 28")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f29: Property[String] = Property("value 29")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f30: Property[String] = Property("value 30")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f31: Property[String] = Property("value 31")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f32: Property[String] = Property("value 32")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f33: Property[String] = Property("value 33")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f34: Property[String] = Property("value 34")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f35: Property[String] = Property("value 35")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f36: Property[String] = Property("value 36")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f37: Property[String] = Property("value 37")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f38: Property[String] = Property("value 38")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f39: Property[String] = Property("value 39")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f40: Property[String] = Property("value 40")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f41: Property[String] = Property("value 41")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f42: Property[String] = Property("value 42")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f43: Property[String] = Property("value 43")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f44: Property[String] = Property("value 44")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f45: Property[String] = Property("value 45")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f46: Property[String] = Property("value 46")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f47: Property[String] = Property("value 47")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f48: Property[String] = Property("value 48")
  @NotBlank(message = "Required") @Size(min = 2, max = 40) val f49: Property[String] = Property("value 49")
}

@JSExportTopLevel("formBench")
object FormBench {
  val fields = 50

  private final class Root(body: AbstractComponent ?=> Unit) extends ElementComponent {
    val tagName                  = "div"
    override def compose(): Unit = DslLayer.render(this)(body)
  }

  private var root: AbstractComponent = null

  @JSExport def mountForm(container: dom.Element): Unit = {
    val model = new FiftyFields()
    root = UiBrowser.render(container)(new Root({
      form(model) {
        var i = 0
        while (i < fields) {
          val name = f"f$i%02d"
          inputContainer(s"Field $i") { input(name) {} }
          i += 1
        }
      }
    }))
  }

  @JSExport def unmountForm(): Unit = {
    if (root != null) Runtime.unmount(root)
    root = null
  }
}
