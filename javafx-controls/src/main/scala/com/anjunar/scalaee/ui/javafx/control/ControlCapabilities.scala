package com.anjunar.scalaee.ui.javafx.control

import javafx.beans.{property as jfxp}
import javafx.collections.ObservableList
import javafx.scene.Node
import javafx.scene.control.{ContextMenu as JfxContextMenu, ToggleGroup}

trait HasText {
  private[ui] def getTextValue: String
  private[ui] def setTextValue(value: String): Unit
}

trait HasEditableText extends HasText {
  private[ui] def fxTextProperty: jfxp.StringProperty
}

trait HasPromptText {
  private[ui] def getPromptTextValue: String
  private[ui] def setPromptTextValue(value: String): Unit
}

trait HasEditable {
  private[ui] def getEditableValue: Boolean
  private[ui] def setEditableValue(value: Boolean): Unit
}

trait HasSelected {
  private[ui] def getSelectedValue: Boolean
  private[ui] def setSelectedValue(value: Boolean): Unit
  private[ui] def fxSelectedProperty: jfxp.BooleanProperty
}

trait HasItems[T] {
  private[ui] def getItemsList: ObservableList[T]
  private[ui] def setItemsList(items: ObservableList[T]): Unit
  private[ui] def setItemsValues(values: Seq[T]): Unit = getItemsList.setAll(values*)
}

trait HasValue[T] {
  private[ui] def getRawValue: T | Null
  private[ui] def setRawValue(value: T | Null): Unit
  private[ui] def fxValueProperty: jfxp.Property[T]
}

trait HasGraphicSlot {
  private[ui] def graphicProperty: jfxp.Property[Node]
}

trait HasContentSlot {
  private[ui] def contentProperty: jfxp.Property[Node]
}

trait HasToggleGroup {
  private[ui] def toggleGroupProperty: jfxp.Property[ToggleGroup]
}

trait HasContextMenu {
  private[ui] def contextMenuProperty: jfxp.ObjectProperty[JfxContextMenu]
}
