package com.anjunar.scalaee.ui.text

import com.anjunar.scalaee.property.{computed, ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.component.AbstractComponent

/** A text is a plain value or a holder (8.4, D4). scala-jfx's `TextValue` on Property: a plain value is written once and
  * registers nothing.
  */
enum ResolvedText:
  case Static(value: String)
  case Reactive(source: ReadOnlyProperty[String])

private[text] trait LowPriorityTextValues:
  given reactiveMapped[T](using textValue: TextValue[T]): TextValue[ReadOnlyProperty[T]] with
    def resolve(value: ReadOnlyProperty[T]): ResolvedText =
      ResolvedText.Reactive(computed {
        val next = value()
        if next == null then ""
        else
          textValue.resolve(next) match
            case ResolvedText.Static(text)     => text
            case ResolvedText.Reactive(source) => source()
      })

trait TextValue[-T]:
  def resolve(value: T): ResolvedText

object TextValue extends LowPriorityTextValues:

  /** Writes a plain value once, or owns a subscription that writes each value of a holder. */
  def applyTo[T](value: T)(setText: String => Unit)(using tv: TextValue[T], owner: AbstractComponent): Subscription =
    owner.checkAlive("TextValue.applyTo")
    tv.resolve(value) match
      case ResolvedText.Static(text) =>
        setText(text)
        Subscription.empty
      case ResolvedText.Reactive(source) =>
        owner.own(source.observe(v => setText(if v == null then "" else v)))

  given string: TextValue[String] with
    def resolve(value: String): ResolvedText = ResolvedText.Static(if value == null then "" else value)

  given stringProperty: TextValue[ReadOnlyProperty[String]] with
    def resolve(value: ReadOnlyProperty[String]): ResolvedText = ResolvedText.Reactive(value)
