package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.StyleDsl.*

/** A read-only progress cell. Values from 0 to 1 are determinate; all other values are clamped. */
final class TableProgressBarCell[S] extends TableCell[S, Double] {
  override protected def renderContent(using AbstractComponent): Unit =
    DslLayer.child(new TableProgressBar(this)) {}
}
