package com.anjunar.scalaee.ui.control.table

import org.scalajs.dom
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on

import scala.scalajs.js

/** A Boolean cell that commits each user toggle atomically through the table edit model. */
final class TableCheckBoxCell[S] extends TableCell[S, Boolean] {

  override private[table] def supportsIntegratedEditor: Boolean = true

  override protected def renderContent(using AbstractComponent): Unit =
    DslLayer.child(new TableCheckBoxEditor(this)) {}
}
