package app.pages

import app.components.Showcase.*
import ui.core.component.AbstractComponent
import ui.core.dsl.ClassDsl.classes
import ui.core.dsl.EventDsl.onClick
import ui.core.dsl.DslLayer.child
import ui.core.layout.Button.button
import ui.core.layout.{Div, HBox}
import ui.core.render.Cursor
import ui.core.i18n.{I18nRuntime, i18n}
import ui.core.state.{Disposable, ListProperty, Property}
import ui.core.render.SsrTextNode
import ui.router.*
import ui.core.remote.RestRequest
import ui.core.statement.KeyedChildren
import org.scalajs.dom

object ButtonPage {
  private var handle: Disposable = null
  def items: ListProperty[String] = ListProperty()
}
