package com.anjunar.scalaee.ui.control.table

import org.scalajs.dom
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.statement.dynamic

import scala.scalajs.js
import scala.util.control.NonFatal

/** A table-managed String editor. The display component is replaced by a native text input only for
  * the active edit session.
  */
final class TableTextFieldCell[S](
    val blurPolicy: TableTextFieldCell.BlurPolicy = TableTextFieldCell.BlurPolicy.Keep
) extends TableCell[S, String] {

  override private[table] def supportsIntegratedEditor: Boolean = true

  override protected def renderContent(using AbstractComponent): Unit =
    dynamic(
      editingProperty.map(
        if (_)
          new TableTextFieldEditor[S, String](
            this,
            value => value,
            value => Right(value),
            blurPolicy
          )
        else new TableTextFieldDisplay[S, String](this, value => value)
      )
    )
}

object TableTextFieldCell {
  enum BlurPolicy {

    /** Moving DOM focus elsewhere leaves the edit session open. */
    case Keep

    /** A blur commits the current input when the value can be written. */
    case Commit

    /** A blur cancels the current edit session. */
    case Cancel
  }
}
