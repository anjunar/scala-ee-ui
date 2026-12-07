package ui.core.layout

import ui.core.state.ReadOnlyProperty

final class BoundTextComponent(text: ReadOnlyProperty[String]) extends TextComponent(text.get) {
  override def compose(): Unit =
    addDisposable(text.observe(setText))
}
