package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.property.ReadOnlyProperty
private final class TableProgressBarTrack(progress: ReadOnlyProperty[Double])
    extends ElementComponent {
  override val tagName: String = "span"

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-progress-bar-cell__track")
    DslLayer.child(new TableProgressBarFill(progress)) {}
  }
}
