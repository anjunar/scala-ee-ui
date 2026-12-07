package com.anjunar.scalaee.ui.control.table

import com.anjunar.scalaee.ui.control.data.ListDataSource
import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}

enum TableEditCancelReason {
  case Explicit
  case Replaced
  case TableDisabled
  case ColumnDisabled
  case RowRemoved
  case RowReplaced
  case SourceReset
  case ColumnUnavailable
  case CellUnavailable
  case Disposed
}
