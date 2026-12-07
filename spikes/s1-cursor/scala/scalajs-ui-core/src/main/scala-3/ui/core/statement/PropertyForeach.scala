package ui.core.statement

import ui.core.component.AbstractComponent
import ui.core.state.{ListProperty, ReadOnlyProperty}

private final class PropertyForeach[V](
    source: ReadOnlyProperty[Seq[V]],
    list: ListProperty[V],
    build: (V, Int) => AbstractComponent ?=> Unit,
    reindexOnStructuralChange: Boolean
) extends Foreach[V](list, build, reindexOnStructuralChange) {
  override def compose(): Unit = {
    super.compose()
    addDisposable(source.observeWithoutInitial(values => list.setAll(values)))
  }
}
