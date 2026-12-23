package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent
import org.scalajs.dom
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.{Property, Subscription}
import com.anjunar.scalaee.ui.statement.dynamic

import java.util.concurrent.atomic.AtomicLong
import scala.util.control.NonFatal
private final class TableTextFieldEditor[S, T](
    val cell: TableCell[S, T],
    formatter: T => String,
    parser: String => Either[String, T],
    blurPolicy: TableTextFieldCell.BlurPolicy
) extends ElementComponent {
  override val tagName: String = "div"

  private[table] val errorProperty = Property(Option.empty[String])
  private[table] var errorId       = ""

  override def compose(): Unit = DslLayer.render(this) {
    addClass("ui-table-text-field-cell__editor-host")
    if (Rendering.isLive(using this)) errorId = TableTextFieldEditor.nextErrorId(Rendering.isBrowser(using this))

    DslLayer.child(new TableTextFieldInput(this, initialText)) {}
    DslLayer.child(new TableTextFieldError(errorProperty, errorId)) {}

    own(errorProperty.observe {
      case Some(message) =>
        cell.addClass("ui-table-cell-edit-error")
        setAttribute("title", message)
      case None =>
        cell.removeClass("ui-table-cell-edit-error")
        removeAttribute("title")
    })
    own(Subscription.onClose(cell.removeClass("ui-table-cell-edit-error")))
  }

  private[table] def inputChanged(value: String): Unit =
    parsed(value) match {
      case Right(converted) =>
        Option(cell.tableView).foreach(_.updateEdit(converted))
        if (errorProperty.get.nonEmpty) errorProperty.set(None)
      case Left(message) if errorProperty.get.nonEmpty => errorProperty.set(Some(message))
      case Left(_)                                     => ()
    }

  private[table] def commit(value: String, backwards: Option[Boolean]): Unit =
    parsed(value) match {
      case Left(message)    => errorProperty.set(Some(message))
      case Right(converted) =>
        errorProperty.set(None)
        val row    = cell.indexProperty.get
        val column = cell.tableColumn
        Option(cell.tableView).foreach { table =>
          table.updateEdit(converted)
          if (table.commitEdit())
            backwards match {
              case Some(reverse) =>
                Option(column).fold(table.focusGridAfterEditor())(
                  table.moveFocusAfterEdit(row, _, reverse)
                )
              case None => table.focusGridAfterEditor()
            }
        }
    }

  private[table] def cancel(): Unit =
    Option(cell.tableView).foreach { table =>
      if (table.cancelEdit()) table.focusGridAfterEditor()
    }

  private[table] def blurred(value: String): Unit =
    if (cell.editing)
      blurPolicy match {
        case TableTextFieldCell.BlurPolicy.Keep   => ()
        case TableTextFieldCell.BlurPolicy.Commit => commit(value, None)
        case TableTextFieldCell.BlurPolicy.Cancel => cancel()
      }

  private def parsed(value: String): Either[String, T] =
    try
      parser(value).left.map(message =>
        Option(message).filter(_.nonEmpty).getOrElse("Invalid value")
      )
    catch {
      case NonFatal(error) =>
        Left(Option(error.getMessage).filter(_.nonEmpty).getOrElse("Invalid value"))
    }

  private def initialText: String =
    Option(cell.tableView)
      .flatMap(table => Option(table.editingValueProperty.get))
      .orElse(Option(cell.itemProperty.get))
      .fold("")(value => formatter(value.asInstanceOf[T]))
}

private object TableTextFieldEditor {
  private val sequence = new AtomicLong()

  def nextErrorId(isBrowser: Boolean): String = {
    val id = s"ui-table-text-field-error-${sequence.incrementAndGet()}"
    if (!isBrowser || dom.document.getElementById(id) == null) id else nextErrorId(isBrowser)
  }
}
