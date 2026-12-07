package app.pages

import ui.core.component.AbstractComponent
import ui.core.component.AbstractComponent.addDisposable
import ui.core.layout.Condition.when
import ui.core.statement.Foreach.{foreach, foreachIndexed}
import ui.core.statement.DynamicComponentRenderer.*
import ui.core.i18n.I18nRuntime
import ui.core.state.{Disposable, Property}

object StatementsPage {
  def render(visible: Property[Boolean])(using AbstractComponent): Unit = {
    val locale = I18nRuntime.require.locale
    addDisposable(Disposable(println("closed")))
    addDisposable(Disposable.empty)
    when(visible) {}
  }
}

final class Shell(url: String) extends AbstractComponent {
  private val runtime = I18nRuntime.managed(AppI18n.config, url, "/base")
  override def compose(): Unit = I18nRuntime.provide(runtime)(using this)
}
