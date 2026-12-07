package app

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, render}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent

final class AppElement(val tagName: String) extends ElementComponent
object AppElement {
  def element(tag: String)(
      body: AppElement ?=> Unit
  )(using AbstractComponent): AppElement =
    child(new AppElement(tag))(body)
}

final class Panel extends ElementComponent {
  val tagName = "div"
  override def compose(): Unit = render(this) {
    div {
      if (Rendering.isBrowser(using this)) println("browser")
    }
  }
}

object Helpers {
  def section(title: String)(body: AbstractComponent ?=> Unit)(using AbstractComponent): Unit =
    if (Rendering.isBrowser) body
}

final class Late extends AbstractComponent {
  override def afterCompose(): Unit = println("after")
}

final class Later extends AbstractComponent {
  override def afterCompose(): Unit = Rendering.afterHydration {
    println("hydrated")
  }(using this)
}
