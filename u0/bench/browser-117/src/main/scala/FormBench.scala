package u0

import org.scalajs.dom
import ui.core.component.AbstractComponent
import ui.core.state.Property
import ui.forms.Form.form
import ui.forms.Input.input
import ui.forms.InputContainer.inputContainer
import ui.forms.validators.{NotBlank, Size}

import scala.annotation.meta.field
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** B-U5 on 1.1.7: a form of 50 inputs bound by name to a model whose fields carry 1.1.7's own validator
  * annotations. The harness types into one input and times the event until it returns: in 1.1.7 every
  * delivery is synchronous, so the last DOM write has happened by then.
  */
final class FiftyFields(
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f00: Property[String] = Property("value 00"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f01: Property[String] = Property("value 01"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f02: Property[String] = Property("value 02"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f03: Property[String] = Property("value 03"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f04: Property[String] = Property("value 04"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f05: Property[String] = Property("value 05"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f06: Property[String] = Property("value 06"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f07: Property[String] = Property("value 07"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f08: Property[String] = Property("value 08"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f09: Property[String] = Property("value 09"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f10: Property[String] = Property("value 10"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f11: Property[String] = Property("value 11"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f12: Property[String] = Property("value 12"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f13: Property[String] = Property("value 13"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f14: Property[String] = Property("value 14"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f15: Property[String] = Property("value 15"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f16: Property[String] = Property("value 16"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f17: Property[String] = Property("value 17"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f18: Property[String] = Property("value 18"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f19: Property[String] = Property("value 19"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f20: Property[String] = Property("value 20"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f21: Property[String] = Property("value 21"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f22: Property[String] = Property("value 22"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f23: Property[String] = Property("value 23"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f24: Property[String] = Property("value 24"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f25: Property[String] = Property("value 25"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f26: Property[String] = Property("value 26"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f27: Property[String] = Property("value 27"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f28: Property[String] = Property("value 28"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f29: Property[String] = Property("value 29"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f30: Property[String] = Property("value 30"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f31: Property[String] = Property("value 31"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f32: Property[String] = Property("value 32"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f33: Property[String] = Property("value 33"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f34: Property[String] = Property("value 34"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f35: Property[String] = Property("value 35"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f36: Property[String] = Property("value 36"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f37: Property[String] = Property("value 37"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f38: Property[String] = Property("value 38"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f39: Property[String] = Property("value 39"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f40: Property[String] = Property("value 40"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f41: Property[String] = Property("value 41"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f42: Property[String] = Property("value 42"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f43: Property[String] = Property("value 43"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f44: Property[String] = Property("value 44"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f45: Property[String] = Property("value 45"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f46: Property[String] = Property("value 46"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f47: Property[String] = Property("value 47"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f48: Property[String] = Property("value 48"),
    @(NotBlank @field)("Required") @(Size @field)(min = 2, max = 40)
    var f49: Property[String] = Property("value 49")
)

@JSExportTopLevel("formBench")
object FormBench {
  val fields = 50

  private var root: AbstractComponent = null

  @JSExport def mountForm(container: dom.Element): Unit = {
    val model = new FiftyFields()
    root = Compat.mount(
      container, {
        form(model) {
          var i = 0
          while (i < fields) {
            val name = f"f$i%02d"
            inputContainer(s"Field $i") { input(name) {} }
            i += 1
          }
        }
      }
    )
  }

  @JSExport def unmountForm(): Unit = {
    if (root != null) Compat.unmount(root)
    root = null
  }
}
