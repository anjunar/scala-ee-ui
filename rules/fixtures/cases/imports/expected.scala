package app.pages

import app.components.Showcase.*
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.classes
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.dsl.DslLayer.child
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.{Div, HBox}
import com.anjunar.scalaee.ui.i18n.{I18nRuntime, i18n}
import com.anjunar.scalaee.property.{Subscription, ListProperty, Property}
import com.anjunar.scalaee.ui.ssr.SsrTextNode
import com.anjunar.scalaee.ui.router.*
import com.anjunar.scalaee.ui.control.data.RestRequest
import com.anjunar.scalaee.ui.statement.KeyedChildren
import org.scalajs.dom

object ButtonPage {
  private var handle: Subscription = null
  def items: ListProperty[String] = ListProperty()
}
