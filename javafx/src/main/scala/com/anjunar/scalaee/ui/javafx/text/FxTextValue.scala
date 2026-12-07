package com.anjunar.scalaee.ui.javafx.text

import com.anjunar.scalaee.property.{computed, Property, Subscription}
import com.anjunar.scalaee.property.javafx.follow
import com.anjunar.scalaee.ui.component.{AbstractComponent, UiThread}
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope.componentScope
import com.anjunar.scalaee.ui.text.{ResolvedText, TextValue}
import javafx.beans.value.{ChangeListener, ObservableValue}

/** What a leading text argument of a JavaFX DSL may be (13.2): whatever is a text to the core (a `String`, a translatable
  * message, a holder of either), and a JavaFX `ObservableValue` of one, as scala-jfx's `TextValue` took. An observable
  * value resolves through a holder that the component in scope owns through Property's bridge, so it is the core's
  * `ResolvedText` wherever a text is resolved. A setter writes an observable string with a listener of its own, as
  * scala-jfx did: the JavaFX value needs no holder in between (B-UI6).
  */
trait FxTextValue[-T] {
  def resolve(value: T)(using owner: AbstractComponent): ResolvedText

  /** Writes `value` through `setText` now and, if it changes, at each change, for as long as `owner` lives. */
  def applyTo(value: T)(setText: String => Unit)(using owner: AbstractComponent): Subscription =
    FxTextValue.applyResolved(resolve(value))(setText)
}

private[text] trait LowestPriorityFxTextValues {

  /** Every text of the core. */
  given core[T](using textValue: TextValue[T]): FxTextValue[T] with {
    override def resolve(value: T)(using owner: AbstractComponent): ResolvedText = textValue.resolve(value)
  }
}

private[text] trait LowPriorityFxTextValues extends LowestPriorityFxTextValues {

  /** An observable value of anything that is a text: its value's text, following both. */
  given observableMapped[T](using textValue: FxTextValue[T]): FxTextValue[ObservableValue[T]] with {
    override def resolve(value: ObservableValue[T])(using owner: AbstractComponent): ResolvedText = {
      val current = FxTextValue.holderOf(value)
      ResolvedText.Reactive(computed {
        val next = current()
        if (next == null) ""
        else
          textValue.resolve(next) match {
            case ResolvedText.Static(text)     => text
            case ResolvedText.Reactive(source) => source()
          }
      })
    }
  }
}

object FxTextValue extends LowPriorityFxTextValues {

  def resolve[T](value: T)(using tv: FxTextValue[T], owner: AbstractComponent): ResolvedText = tv.resolve(value)

  /** Writes a plain value once, or owns a subscription that writes each value of a holder (9.1, M1). */
  def applyTo[T](value: T)(setText: String => Unit)(using tv: FxTextValue[T], owner: AbstractComponent): Subscription = {
    owner.checkAlive("TextValue.applyTo")
    tv.applyTo(value)(setText)
  }

  private[text] def applyResolved(text: ResolvedText)(setText: String => Unit)(using owner: AbstractComponent): Subscription =
    text match {
      case ResolvedText.Static(value) =>
        setText(value)
        Subscription.empty
      case ResolvedText.Reactive(source) =>
        // A holder written off the UI thread fails here, before the widget sees the value (T3).
        owner.own(source.observe { v =>
          UiThread.check("text")
          setText(if (v == null) "" else v)
        })
    }

  given observableString: FxTextValue[ObservableValue[String]] with {
    override def resolve(value: ObservableValue[String])(using owner: AbstractComponent): ResolvedText = {
      val current = holderOf(value)
      ResolvedText.Reactive(computed {
        val next = current()
        if (next == null) "" else next
      })
    }

    // One listener per setter, as scala-jfx's `subscribe`; the thread is checked before the widget sees a value (T3).
    override def applyTo(value: ObservableValue[String])(setText: String => Unit)(using
        owner: AbstractComponent
    ): Subscription = {
      val first = value.getValue
      setText(if (first == null) "" else first)
      val listener: ChangeListener[String] = (_, _, next) => {
        UiThread.check("text")
        setText(if (next == null) "" else next)
      }
      value.addListener(listener)
      owner.own(Subscription.onClose(value.removeListener(listener)))
    }
  }

  /** A holder that follows `value` for as long as `owner` lives. */
  private[text] def holderOf[T](value: ObservableValue[T])(using owner: AbstractComponent): Property[T] = {
    val holder = Property[T](value.getValue)
    holder.follow(value)
    holder
  }
}
