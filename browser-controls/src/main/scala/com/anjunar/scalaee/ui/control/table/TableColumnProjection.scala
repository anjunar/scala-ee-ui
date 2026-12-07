package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.html.Div
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.statement.foreach

/** Physical, box-less slots let Runtime move even virtual/custom cell renderers intact. */
private[table] final class TableColumnProjection[S](
    table: TableView[S],
    body: TableColumn[S, ?] => AbstractComponent ?=> Unit
) extends AbstractCustomComponent {
  override def compose(): Unit = DslLayer.render(this) {
    // 1.x's KeyedChildren over columns of its own: written only once hydration has claimed the server's slots (F29).
    val initial = table.visibleLeafColumns.get
    val shown   = Property[Seq[TableColumn[S, ?]]](initial)
    foreach(shown, (column: TableColumn[S, ?]) => column) { column =>
      div {
        addClass("ui-table-column-slot")
        summon[Div].setStyle("display", "contents")
        body(column.get)
      }
    }
    var ready = !Rendering.isHydrating(using this)
    own(table.visibleLeafColumns.onChange { (_, columns) =>
      if (ready) shown.set(columns)
    })
    Rendering.afterHydration {
      if (!isDisposed) {
        ready = true
        if (table.visibleLeafColumns.get != initial) shown.set(table.visibleLeafColumns.get)
      }
    }(using this)
  }
}
