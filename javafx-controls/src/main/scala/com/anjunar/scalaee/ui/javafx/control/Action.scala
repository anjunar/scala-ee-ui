package com.anjunar.scalaee.ui.javafx.control

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.text.ResolvedText
import com.anjunar.scalaee.ui.javafx.fx.FxBooleanSource
import com.anjunar.scalaee.ui.javafx.input.KeyChord
import javafx.beans.property.{ReadOnlyBooleanWrapper, ReadOnlyObjectWrapper}
import javafx.beans.value.ObservableValue
import javafx.scene.Node
import javafx.util.Subscription

/** Reusable UI command descriptor binding text, icon factory, keyboard shortcut, and enabled
  * state onto buttons, menu items, and context menus without retaining unmounted controls.
  *
  * Because a JavaFX `Node` can appear in at most one parent at a time, `graphic` is a factory
  * invoked once per bound control. Its text is resolved for each control it is bound to, in that control's tree: a
  * message follows the tree's language, an observable is followed for as long as the control lives (6.6, UI3).
  */
final class Action private (
    private val resolveText: AbstractComponent => ResolvedText,
    private val enabledCurrent: () => Boolean,
    private val observeEnabled: (Boolean => Unit) => Subscription,
    val accelerator: ObservableValue[Option[KeyChord]],
    val graphic: () => Option[Node],
    private val runAction: () => Unit
) {

  def isEnabled: Boolean = enabledCurrent()

  def trigger(): Unit =
    if (enabledCurrent()) runAction()

  private[ui] def bindTextTo(owner: AbstractComponent)(sink: String => Unit): Subscription = {
    owner.checkAlive("Action.bindTextTo")
    resolveText(owner) match {
      case ResolvedText.Static(value) =>
        sink(value)
        Subscription.EMPTY
      case ResolvedText.Reactive(source) =>
        val owned = owner.own(source.observe(v => if (!owner.isDisposed) sink(if (v == null) "" else v)))
        () => owned.close()
    }
  }

  private[ui] def bindDisabledTo(owner: AbstractComponent)(setDisabled: Boolean => Unit): Subscription = {
    owner.checkAlive("Action.bindDisabledTo")
    setDisabled(!enabledCurrent())
    owner.ownFx(
      observeEnabled(en => if (!owner.isDisposed) setDisabled(!en))
    )
  }

  private[ui] def bindAcceleratorTo(
      owner: AbstractComponent
  )(sink: Option[KeyChord] => Unit): Subscription = {
    owner.checkAlive("Action.bindAcceleratorTo")
    owner.ownFx(
      accelerator.subscribe { chordOpt =>
        if (!owner.isDisposed) sink(Option(chordOpt).flatten)
      }
    )
  }
}

object Action {
  private val alwaysTrueObs: ObservableValue[Boolean] =
    new ReadOnlyObjectWrapper[Boolean](true).getReadOnlyProperty

  private val noChordObs: ObservableValue[Option[KeyChord]] =
    new ReadOnlyObjectWrapper[Option[KeyChord]](None).getReadOnlyProperty

  def apply[T](
      label: T,
      shortcut: Option[KeyChord] = None,
      icon: () => Option[Node] = () => None
  )(onTrigger: => Unit)(using tv: FxTextValue[T]): Action =
    new Action(
      resolveText = owner => tv.resolve(label)(using owner),
      enabledCurrent = () => true,
      observeEnabled = f => { f(true); Subscription.EMPTY },
      accelerator =
        if (shortcut.isEmpty) noChordObs
        else new ReadOnlyObjectWrapper[Option[KeyChord]](shortcut).getReadOnlyProperty,
      graphic = icon,
      runAction = () => onTrigger
    )

  def apply[T, S](
      label: T,
      enabled: S,
      shortcut: ObservableValue[Option[KeyChord]],
      icon: () => Option[Node]
  )(onTrigger: => Unit)(using tv: FxTextValue[T], eb: FxBooleanSource[S]): Action =
    new Action(
      resolveText = owner => tv.resolve(label)(using owner),
      enabledCurrent = () => eb.current(enabled),
      observeEnabled = eb.observe(enabled),
      accelerator = shortcut,
      graphic = icon,
      runAction = () => onTrigger
    )

  def enabled[T, S](
      label: T,
      enabled: S,
      shortcut: Option[KeyChord] = None,
      icon: () => Option[Node] = () => None
  )(onTrigger: => Unit)(using tv: FxTextValue[T], eb: FxBooleanSource[S]): Action =
    apply(
      label = label,
      enabled = enabled,
      shortcut =
        if (shortcut.isEmpty) noChordObs
        else new ReadOnlyObjectWrapper[Option[KeyChord]](shortcut).getReadOnlyProperty,
      icon = icon
    )(onTrigger)

  def reactiveShortcut[T](
      label: T,
      shortcut: ObservableValue[Option[KeyChord]],
      icon: () => Option[Node] = () => None
  )(onTrigger: => Unit)(using tv: FxTextValue[T]): Action =
    apply(
      label = label,
      enabled = alwaysTrueObs,
      shortcut = shortcut,
      icon = icon
    )(onTrigger)
}
