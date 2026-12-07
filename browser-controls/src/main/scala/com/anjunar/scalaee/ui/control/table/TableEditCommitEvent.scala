package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.control.data.ListDataSource
import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}

final case class TableEditCommitEvent[S, T](
    tableView: TableView[S],
    tableColumn: TableColumn[S, T],
    position: TablePosition[S],
    rowValue: S,
    oldValue: T,
    newValue: T
)
