package app.pages

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.component.AbstractComponent.own
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.statement.{foreach, foreachIndexed}
import com.anjunar.scalaee.ui.statement.*
import com.anjunar.scalaee.ui.i18n.I18nRuntime
import com.anjunar.scalaee.property.{Subscription, Property}

object StatementsPage {
  def render(visible: Property[Boolean])(using AbstractComponent): Unit = {
    val locale = I18nRuntime.require.locale
    own(Subscription.onClose(println("closed")))
    own(Subscription.empty)
    when(visible) {}
  }
}

final class Shell(url: String) extends AbstractComponent {
  private val runtime = I18nRuntime.managed(AppI18n.config, url, "/base")
  override def compose(): Unit = I18nRuntime.provide(runtime)(using this)
}
