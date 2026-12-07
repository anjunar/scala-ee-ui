package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.StyleDsl.*
private final class TableProgressBar[S](cell: TableProgressBarCell[S]) extends ElementComponent {
  override val tagName: String = "span"

  private val progress = cell.itemProperty.map {
    case null  => 0.0
    case value => normalized(value.asInstanceOf[Double])
  }

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-progress-bar-cell")
    setAttribute("role", "progressbar")
    setAttribute("aria-valuemin", "0")
    setAttribute("aria-valuemax", "100")
    own(
      progress.observe(value => setAttribute("aria-valuenow", math.round(value * 100).toString))
    )
    DslLayer.child(new TableProgressBarTrack(progress)) {}
  }

  private def normalized(value: Double): Double =
    if (value.isNaN) 0.0 else math.max(0.0, math.min(1.0, value))
}
