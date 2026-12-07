package ui.core.statement

import ui.core.component.{AbstractComponent, AbstractCustomComponent}

private final class ForeachItem[V](
    initialValue: V,
    index: Int,
    build: (V, Int) => AbstractComponent ?=> Unit
) extends AbstractCustomComponent {
  private var value: V = initialValue

  def updateValue(next: V): Unit =
    value = next

  override def compose(): Unit =
    build(value, index)(using this)
}
