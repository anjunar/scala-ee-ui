package example

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.component.AbstractCustomComponent
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.javafx.control.button.Button.button
import com.anjunar.scalaee.ui.javafx.control.text.Label.label
import com.anjunar.scalaee.ui.javafx.dsl.EventDsl.onAction
import com.anjunar.scalaee.ui.javafx.dsl.LayoutDsl.spacing
import com.anjunar.scalaee.ui.javafx.layout.VBox.vbox

final class Counter extends AbstractCustomComponent {

  override def compose(): Unit =
    render(this) {
      val count = Property(0)

      vbox {
        spacing = 12
        label(count.map(n => s"Count: $n")) {}
        button("Increment") {
          onAction(_ => count.set(count.get + 1))
        }
      }
    }
}
