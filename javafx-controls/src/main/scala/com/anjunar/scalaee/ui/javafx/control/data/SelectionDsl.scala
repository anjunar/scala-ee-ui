package com.anjunar.scalaee.ui.javafx.control.data

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import javafx.beans.property.{Property, SimpleObjectProperty}
import javafx.beans.value.ObservableValue
import javafx.collections.ObservableList
import javafx.scene.control.{MultipleSelectionModel, SelectionMode}
import javafx.util.Subscription

trait HasSelection[A] {
  private[ui] def selection: MultipleSelectionModel[A]

  /** True while the control's items deliver a change, from before its selection model sees it to after: the model's
    * selection then passes through states that a removal and an addition cause, which a binding does not report (13.2).
    */
  private[ui] def isInItemsMutation: Boolean = false

  /** Runs `cb` once the control's items have delivered a change and its selection model has followed it. */
  private[ui] def onAfterItemsMutation(cb: () => Unit): Subscription = Subscription.EMPTY

  /** Where `item` is in the control's items, or -1. */
  private[ui] def indexOfItem(item: A): Int = -1
}


object SelectionDsl {
  def selectedItem[C <: AbstractComponent, A](using
      scope: C
  )(using
      ev: C <:< HasSelection[A]
  ): ObservableValue[Option[A]] = {
    scope.checkAlive("selectedItem")
    ev(scope).selection.selectedItemProperty().map[Option[A]](a => Some(a)).orElse(None)
  }

  def selectedItems[C <: AbstractComponent, A](using
      scope: C
  )(using
      ev: C <:< HasSelection[A]
  ): ObservableList[A] = {
    scope.checkAlive("selectedItems")
    ev(scope).selection.getSelectedItems
  }

  def selectionMode[C <: AbstractComponent](using
      scope: C
  )(using
      ev: C <:< HasSelection[?]
  ): SelectionMode = ev(scope).selection.getSelectionMode

  def selectionMode_=[C <: AbstractComponent](mode: SelectionMode)(using
      scope: C
  )(using
      ev: C <:< HasSelection[?]
  ): Unit = ev(scope).selection.setSelectionMode(mode)

  def selectedItemProperty[C <: AbstractComponent, A](using
      scope: C
  )(using
      ev: C <:< HasSelection[A]
  ): Property[Option[A]] = {
    val model    = ev(scope).selection
    val property = new SimpleObjectProperty(Option(model.getSelectedItem))
    bindSelectedItem(property)
    property
  }

  def bindSelectedItem[C <: AbstractComponent, A](property: Property[Option[A]])(using
      scope: C
  )(using
      ev: C <:< HasSelection[A]
  ): Subscription = {
    val control = ev(scope)
    val model   = control.selection
    var syncing = false

    def select(next: Option[A]): Unit =
      Option(next).flatten match {
        case Some(item) => model.select(item)
        case None       => model.clearSelection()
      }

    select(property.getValue)
    val fromProperty = property.subscribe { (_: Option[A], next: Option[A]) =>
      if (!syncing && !scope.isDisposed) {
        syncing = true
        try select(next)
        finally syncing = false
      }
    }
    val fromSelection = model.selectedItemProperty().subscribe { (_: A, next: A) =>
      if (!syncing && !scope.isDisposed && !control.isInItemsMutation) {
        syncing = true
        try property.setValue(Option(next))
        finally syncing = false
      }
    }
    // After a change of the items: the bound item, where it still is, stays selected; a row that moved keeps its
    // selection although JavaFX saw a removal and an addition (13.2). Where the item is gone, the binding follows what
    // the model selected.
    val afterItems = control.onAfterItemsMutation { () =>
      if (!syncing && !scope.isDisposed) {
        syncing = true
        try {
          val wanted = Option(property.getValue).flatten
          val index  = wanted.fold(-1)(control.indexOfItem)
          if (index >= 0) {
            if (model.getSelectedIndex != index || model.getSelectedItem != wanted.get) model.clearAndSelect(index)
          } else {
            val now = Option(model.getSelectedItem)
            if (now != wanted) property.setValue(now)
          }
        } finally syncing = false
      }
    }
    scope.ownFx(Subscription.combine(fromProperty, fromSelection, afterItems))
  }
}
