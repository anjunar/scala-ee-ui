package com.anjunar.scalaee.ui.control

import com.anjunar.scalaee.property.{ListProperty, Property}

/** The operations of 1.1.7's list that the suites used and Property's list has no method for, or has with another
  * meaning.
  *
  * 1.x's `setAll` was always a `Reset`, after which the selection, focus and edit models find their rows again by
  * identity. Property's `setAll` reports the difference: equal elements stay, so a list of distinct instances that are
  * equal by value does not change, and a single replaced element is an update, which the models adopt in place. A suite
  * about what a reset does uses [[resetAll]]; one about a difference, `setAll`.
  */
private[control] object ListOperations {

  extension [T](list: ListProperty[T]) {

    /** 1.x's `patchInPlace`: the `replaced` elements from `from` on become `patch`, in one write. */
    def patchInPlace(from: Int, patch: Seq[T], replaced: Int): Unit =
      list.setAll(list.snapshot.patch(from, patch, replaced))

    /** 1.x's `setAll`: the list is emptied and filled again in one write, which the controls' data source reports as a
      * `Reset` (a change of several steps, `ListDataSource.changesOf`).
      */
    def resetAll(elements: IterableOnce[T]): Unit = {
      val next = Vector.from(elements)
      Property.batch {
        list.clear()
        list.addAll(next)
      }
    }

    /** 1.x's `notified()`: a `Reset` with the same elements, for elements that changed in place. */
    def notified(): Unit = resetAll(list.snapshot)
  }
}
