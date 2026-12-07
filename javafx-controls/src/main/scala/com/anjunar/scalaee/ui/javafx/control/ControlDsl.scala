package com.anjunar.scalaee.ui.javafx.control

import com.anjunar.scalaee.property.javafx.{asFxProperty, asFxBooleanProperty}
import com.anjunar.scalaee.property.{ReadOnlyProperty, ReadOnlyListProperty}
import com.anjunar.scalaee.property.javafx.{asObservable, asObservableList}
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.control.input.Tooltip
import com.anjunar.scalaee.ui.javafx.component.{NodeComponent, FxSlotComponent}
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxObservables, FxThreadGuard}
import javafx.beans.{Observable, property as jfxp}
import javafx.beans.value.ObservableValue
import javafx.collections.ObservableList
import javafx.scene.{Node, control as jfxc}
import javafx.util.Subscription

object ControlDsl {

  // --- HasText / HasEditableText ---

  def controlText[C <: AbstractComponent](using scope: C)(using ev: C <:< HasText): String = {
    scope.checkAlive("controlText")
    ev(scope).getTextValue
  }

  def controlText_=[C <: AbstractComponent, T](value: T)(using
      scope: C
  )(using ev: C <:< HasText, tv: FxTextValue[T]): Unit = {
    val target = ev(scope)
    FxTextValue.applyTo(value) { str =>
      if (!scope.isDisposed) target.setTextValue(str)
    }(using tv, scope)
  }

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindText[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[String])(using
      scope: C
  )(using ev: C <:< HasEditableText): Subscription =
    bindText[C](prop.asFxProperty(using FxBridgeScope.componentScope(using scope)))

  def bindText[C <: AbstractComponent](prop: jfxp.Property[String])(using
      scope: C
  )(using ev: C <:< HasEditableText): Subscription =
    FxObservables.bindBidirectional(ev(scope).fxTextProperty, prop)(using scope)

  // --- HasPromptText ---

  def promptText[C <: AbstractComponent](using scope: C)(using ev: C <:< HasPromptText): String = {
    scope.checkAlive("promptText")
    ev(scope).getPromptTextValue
  }

  def promptText_=[C <: AbstractComponent, T](value: T)(using
      scope: C
  )(using ev: C <:< HasPromptText, tv: FxTextValue[T]): Unit = {
    val target = ev(scope)
    FxTextValue.applyTo(value) { str =>
      if (!scope.isDisposed) target.setPromptTextValue(str)
    }(using tv, scope)
  }

  // --- HasEditable ---

  def editable[C <: AbstractComponent](using scope: C)(using ev: C <:< HasEditable): Boolean = {
    scope.checkAlive("editable")
    ev(scope).getEditableValue
  }

  def editable_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< HasEditable): Unit = {
    scope.checkAlive("editable_=")
    ev(scope).setEditableValue(value)
  }

  def editable_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< HasEditable, src: FxBooleanSource[S]): Unit = {
    scope.checkAlive("editable_=")
    val target = ev(scope)
    scope.ownFx(src.observe(value) { v =>
      if (!scope.isDisposed) target.setEditableValue(v)
    })
  }

  // --- HasSelected ---

  def selected[C <: AbstractComponent](using scope: C)(using ev: C <:< HasSelected): Boolean = {
    scope.checkAlive("selected")
    ev(scope).getSelectedValue
  }

  def selected_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< HasSelected): Unit = {
    scope.checkAlive("selected_=")
    ev(scope).setSelectedValue(value)
  }

  def selected_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< HasSelected, src: FxBooleanSource[S]): Unit = {
    scope.checkAlive("selected_=")
    val target = ev(scope)
    scope.ownFx(src.observe(value) { v =>
      if (!scope.isDisposed) target.setSelectedValue(v)
    })
  }

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindSelected[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[Boolean])(using
      scope: C
  )(using ev: C <:< HasSelected): Subscription =
    bindSelected[C](prop.asFxBooleanProperty(using FxBridgeScope.componentScope(using scope)))

  def bindSelected[C <: AbstractComponent](prop: jfxp.BooleanProperty)(using
      scope: C
  )(using ev: C <:< HasSelected): Subscription = {
    scope.checkAlive("bindSelected")
    val target = ev(scope).fxSelectedProperty
    target.bindBidirectional(prop)
    scope.ownFx(() => target.unbindBidirectional(prop))
  }

  def newToggleGroup(configure: jfxc.ToggleGroup => Unit = _ => ()): jfxc.ToggleGroup = {
    val group = new jfxc.ToggleGroup()
    configure(group)
    group
  }

  def toggleGroup[C <: AbstractComponent](using scope: C)(using
      ev: C <:< HasToggleGroup
  ): jfxc.ToggleGroup | Null = ev(scope).toggleGroupProperty.getValue

  def toggleGroup_=[C <: AbstractComponent](group: jfxc.ToggleGroup | Null)(using scope: C)(using
      ev: C <:< HasToggleGroup
  ): Unit = {
    val property = ev(scope).toggleGroupProperty
    property.getBean match {
      case node: Node => FxThreadGuard.checkNodeMutation(node, "toggleGroup")
      case _          => ()
    }
    property.setValue(group)
    if (group != null) {
      scope.ownFx(() => if (property.getValue eq group) property.setValue(null))
    }
  }

  // --- HasItems[T] ---

  def items[C <: AbstractComponent, T](using scope: C)(using
      ev: C <:< HasItems[T]
  ): ObservableList[T] = {
    scope.checkAlive("items")
    ev(scope).getItemsList
  }

  /** The same for a list holder, through Property's bridge in the component's scope (13.2). */
  def items_=[C <: AbstractComponent, T](list: ReadOnlyListProperty[T])(using scope: C)(using
      ev: C <:< HasItems[T]
  ): Unit =
    items_=[C, T](list.asObservableList(using FxBridgeScope.componentScope(using scope)))

  def items_=[C <: AbstractComponent, T](list: ObservableList[T])(using scope: C)(using
      ev: C <:< HasItems[T]
  ): Unit = {
    scope.checkAlive("items")
    ev(scope).setItemsList(list)
  }

  def items_=[C <: AbstractComponent, T](values: Seq[T])(using scope: C)(using
      ev: C <:< HasItems[T]
  ): Unit = {
    scope.checkAlive("items")
    ev(scope).setItemsValues(values)
  }

  def value[C <: AbstractComponent, T](using scope: C)(using ev: C <:< HasValue[T]): Option[T] = {
    scope.checkAlive("value")
    Option(ev(scope).getRawValue.asInstanceOf[T])
  }

  def value_=[C <: AbstractComponent, T](next: Option[T])(using scope: C)(using
      ev: C <:< HasValue[T]
  ): Unit = {
    scope.checkAlive("value")
    ev(scope).setRawValue(nullableValue(next))
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def value_=[C <: AbstractComponent, T](next: ReadOnlyProperty[Option[T]])(using scope: C)(using
      ev: C <:< HasValue[T]
  ): Unit =
    value_=[C, T](next.asObservable(using FxBridgeScope.componentScope(using scope)))

  def value_=[C <: AbstractComponent, T](next: ObservableValue[Option[T]])(using scope: C)(using
      ev: C <:< HasValue[T]
  ): Unit = {
    scope.checkAlive("value")
    val resolved = ev(scope)
    scope.ownFx(next.subscribe { opt =>
      if (!scope.isDisposed) resolved.setRawValue(nullableValue(opt))
    })
  }

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindValue[C <: AbstractComponent, T](prop: com.anjunar.scalaee.property.Property[T])(using scope: C)(using
      ev: C <:< HasValue[T]
  ): Subscription =
    bindValue[C, T](prop.asFxProperty(using FxBridgeScope.componentScope(using scope)))

  def bindValue[C <: AbstractComponent, T](prop: jfxp.Property[T])(using scope: C)(using
      ev: C <:< HasValue[T]
  ): Subscription =
    FxObservables.bindBidirectional(ev(scope).fxValueProperty, prop)(using scope)

  /** Two-way Option[T] <-> nullable JavaFX valueProperty binding (§3.4 Null-Grenze). */
  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindOptionValue[C <: AbstractComponent, T](prop: com.anjunar.scalaee.property.Property[Option[T]])(using scope: C)(using
      ev: C <:< HasValue[T]
  ): Subscription =
    bindOptionValue[C, T](prop.asFxProperty(using FxBridgeScope.componentScope(using scope)))

  def bindOptionValue[C <: AbstractComponent, T](prop: jfxp.Property[Option[T]])(using scope: C)(using
      ev: C <:< HasValue[T]
  ): Subscription = {
    scope.checkAlive("bindOptionValue")
    val fxProp = ev(scope).fxValueProperty
    var syncing = false

    fxProp.setValue(nullableValue(prop.getValue).asInstanceOf[T])
    val subScala = prop.subscribe { (_: Option[T], opt: Option[T]) =>
      if (!syncing && !scope.isDisposed) {
        syncing = true
        try fxProp.setValue(nullableValue(opt).asInstanceOf[T])
        finally syncing = false
      }
    }

    val subFx = fxProp.subscribe { (_: T, raw: T) =>
      if (!syncing && !scope.isDisposed) {
        syncing = true
        try prop.setValue(Option(raw))
        finally syncing = false
      }
    }

    scope.ownFx(Subscription.combine(subScala, subFx))
  }

  private def nullableValue[T](value: Option[T]): T | Null =
    Option(value).flatten.getOrElse(null)

  // --- Labeled: contentDisplay ---

  def contentDisplay[C <: AbstractComponent](using scope: C)(using
      ev: C <:< LabeledComponent[?]
  ): jfxc.ContentDisplay = {
    scope.checkAlive("contentDisplay")
    ev(scope).labeledNode.getContentDisplay
  }

  def contentDisplay_=[C <: AbstractComponent](value: jfxc.ContentDisplay)(using scope: C)(using
      ev: C <:< LabeledComponent[?]
  ): Unit = {
    scope.checkAlive("contentDisplay_=")
    val labeled = ev(scope).labeledNode
    FxThreadGuard.checkNodeMutation(labeled, "Labeled.contentDisplay")
    labeled.setContentDisplay(value)
  }

  // --- Shared graphic { ... } & content { ... } slots ---

  def graphic(body: AbstractComponent ?=> Unit)(using
      scope: AbstractComponent,
      owner: AbstractComponent & HasGraphicSlot
  ): FxSlotComponent[Node] = {
    val target = DslLayer.innermostSlotOwner(owner, scope, "graphic")
    val slot   = FxSlotComponent.propertySlot("graphic", target.graphicProperty)
    DslLayer.child(slot)(body)(using scope)
  }

  def content(body: AbstractComponent ?=> Unit)(using
      scope: AbstractComponent,
      owner: AbstractComponent & HasContentSlot
  ): FxSlotComponent[Node] = {
    val target = DslLayer.innermostSlotOwner(owner, scope, "content")
    val slot   = FxSlotComponent.propertySlot("content", target.contentProperty)
    DslLayer.child(slot)(body)(using scope)
  }

  // --- Tooltip installation on any NodeComponent (Detached lifecycle cleanup) ---

  def tooltipText[C <: AbstractComponent](using scope: C)(using ev: C <:< NodeComponent[?]): String = {
    scope.checkAlive("tooltipText")
    Tooltip.installedOn(ev(scope)).fold("")(_.getTextValue)
  }

  def tooltipText_=[C <: AbstractComponent, T](value: T)(using scope: C)(using
      ev: C <:< NodeComponent[?],
      tv: FxTextValue[T]
  ): Unit = {
    scope.checkAlive("tooltipText")
    Tooltip.installedOn(ev(scope)) match {
      case Some(tip) => tip.bindCaption(value)
      case None      => Tooltip.tooltip(value)()
    }
  }
}
