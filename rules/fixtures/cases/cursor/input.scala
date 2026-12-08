package app

import ui.core.component.{AbstractComponent, Runtime}
import ui.core.dsl.DslLayer.{child, render}
import ui.core.layout.Div.div
import ui.core.render.Cursor

final class AppElement(val tagName: String) extends AbstractComponent
object AppElement {
  def element(tag: String)(
      body: AppElement ?=> Cursor ?=> Unit
  )(using AbstractComponent, Cursor): AppElement =
    child(new AppElement(tag))(body)
}

final class Panel extends AbstractComponent {
  val tagName = "div"
  override def compose(cursor: Cursor): Unit = render(this, cursor) {
    div {
      if (cursor.isBrowser) println("browser")
    }
  }
}

object Helpers {
  def section(title: String)(body: (AbstractComponent, Cursor) ?=> Unit)(using cursor: Cursor): Unit =
    if (summon[Cursor].isBrowser) body
}

final class Late extends AbstractComponent {
  override def afterCompose(cursor: Cursor): Unit = println("after")
}

final class Later extends AbstractComponent {
  override def afterCompose(cursor: Cursor): Unit = cursor.afterHydration { () =>
    println("hydrated")
  }
}

final class Soon extends AbstractComponent {
  private def ready(): Unit = println("ready")
  override def afterCompose(cursor: Cursor): Unit = cursor.afterHydration(() => ready())
}

final class Hook(callback: () => Unit) extends AbstractComponent {
  override def afterCompose(cursor: Cursor): Unit = cursor.afterHydration(callback)
}

final class Row extends AbstractComponent {
  val tagName = "li"
  override def compose(cursor: Cursor): Unit = {
    Runtime.mount(new Label("a"), cursor, Some(this))
    Runtime.mount(
      new Label("b"),
      cursor,
      Some(this)
    )
    Runtime.mount(new Label("c"), summon[Cursor], parent = Some(this), childIndex = Some(0))
    Runtime.mount(new AbstractComponent {
      override def compose(cursor: Cursor): Unit = Runtime.mount(new Label("d"), cursor, Some(this))
    }, cursor, Some(this))
  }
  def append(): Unit = Runtime.mount(new Label("e"), Runtime.contentCursor(this), Some(this))
  def before(cursor: Cursor): Unit = Runtime.mount(new Label("f"), cursor.before(host), Some(this))
}

// 1.1.7's virtual component: no element of its own.
final class Fragment extends AbstractComponent {
  override val tagName: String = ""
  def label: String = "fragment"
}

// Code expanded from an inline DSL function: a summoned cursor nothing reads.
object Expanded {
  def field(title: String)(using AbstractComponent, Cursor): Unit = {
    val owner = summon[AbstractComponent]
    val cursor = summon[Cursor]
    println(title + owner)
  }
}
