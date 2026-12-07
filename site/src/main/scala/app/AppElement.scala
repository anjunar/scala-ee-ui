package app

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer.child
import com.anjunar.scalaee.ui.html.ElementComponent

/** Semantic HTML slots of the demo, independent of its visual design. */
final class AppElement(val tagName: String) extends ElementComponent
object AppElement {
  def element(tag: String)(
      body: AppElement ?=> Unit
  )(using AbstractComponent): AppElement =
    child(new AppElement(tag))(body)
}
