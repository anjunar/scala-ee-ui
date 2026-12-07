package com.anjunar.scalaee.ui.viewport

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.ClassDsl.classIf
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, render}
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.TextComponent.text

final class Notification(conf: Viewport.NotificationConf) extends ElementComponent {
  val tagName = "div"

  override def compose(): Unit = {

    render(this) {
      addClass("scalajs-ui-viewport-notification")
      addClass(conf.kind.cssClass)
      classIf("is-hidden", conf.visible.map(!_))

      onClick { _ =>
        Viewport.closeNotification(conf)
      }

      text(conf.message) {}
    }

  }
}

object Notification {
  def notification(conf: Viewport.NotificationConf)(using AbstractComponent): Notification =
    child(new Notification(conf)) {}
}
