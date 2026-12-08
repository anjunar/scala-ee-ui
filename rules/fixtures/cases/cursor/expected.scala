package app

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, render}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractCustomComponent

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

final class Soon extends AbstractComponent {
  private def ready(): Unit = println("ready")
  override def afterCompose(): Unit = Rendering.afterHydration(ready())(using this)
}

final class Hook(callback: () => Unit) extends AbstractComponent {
  override def afterCompose(): Unit = Rendering.afterHydration(callback())(using this)
}

final class Row extends ElementComponent {
  val tagName = "li"
  override def compose(): Unit = {
    Runtime.mount(new Label("a"), this)
    Runtime.mount(
      new Label("b"),
      this
    )
    Runtime.mount(new Label("c"), parent = this, index = 0)
    Runtime.mount(new AbstractComponent {
      override def compose(): Unit = Runtime.mount(new Label("d"), this)
    }, this)
  }
  def append(): Unit = Runtime.mount(new Label("e"), this)
  def before(cursor: Cursor): Unit = Runtime.mount(new Label("f"), cursor.before(host), Some(this))
}

// 1.1.7's virtual component: no element of its own.
final class Fragment extends AbstractCustomComponent {
  def label: String = "fragment"
}

// Code expanded from an inline DSL function: a summoned cursor nothing reads.
object Expanded {
  def field(title: String)(using AbstractComponent): Unit = {
    val owner = summon[AbstractComponent]
    println(title + owner)
  }
}
