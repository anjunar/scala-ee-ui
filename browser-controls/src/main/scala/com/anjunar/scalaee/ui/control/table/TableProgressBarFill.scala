package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.ui.browser.Engine
private final class TableProgressBarFill(progress: ReadOnlyProperty[Double])
    extends ElementComponent {
  override val tagName: String = "span"

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-progress-bar-cell__fill")
    style {
      width = progress.map(value => s"${Engine.number(value * 100)}%")
    }
  }
}
