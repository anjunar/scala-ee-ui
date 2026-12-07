package com.anjunar.scalaee.ui.javafx.control.data

import javafx.collections.ListChangeListener
import org.scalatest.funsuite.AnyFunSuite

class IndexListSpec extends AnyFunSuite {
  test("holds the numbers below its size and reports growth and shrinking as one change") {
    val list    = new IndexList(3)
    var changes = Vector.empty[String]
    list.addListener((change: ListChangeListener.Change[? <: Integer]) =>
      while (change.next())
        changes :+= s"${change.getFrom}-${change.getTo} +${change.getAddedSize} -${change.getRemovedSize}"
    )
    assert(list.get(2) == 2 && list.size == 3)
    list.resize(1_000_000)
    assert(list.size == 1_000_000 && list.get(999_999) == 999_999)
    list.resize(2)
    assert(changes == Vector("3-1000000 +999997 -0", "2-2 +0 -999998"))
    assertThrows[IndexOutOfBoundsException](list.get(2))
  }
}
