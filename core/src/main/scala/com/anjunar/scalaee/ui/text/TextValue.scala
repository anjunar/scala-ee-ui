package com.anjunar.scalaee.ui.text

import com.anjunar.scalaee.property.{computed, Property, ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.i18n.{I18nRuntime, RuntimeMessage}

/** A text is a plain value or a holder (8.1 D2, 9.1). A plain value is written once and registers nothing. */
enum ResolvedText:
  case Static(value: String)
  case Reactive(source: ReadOnlyProperty[String])

private[text] trait LowPriorityTextValues:
  /** A holder of anything that is a text: its value's text, following both the holder and that text. */
  given reactiveMapped[T](using textValue: TextValue[T]): TextValue[ReadOnlyProperty[T]] with
    def resolve(value: ReadOnlyProperty[T])(using owner: AbstractComponent): ResolvedText =
      ResolvedText.Reactive(computed {
        val next = value()
        if next == null then ""
        else
          textValue.resolve(next) match
            case ResolvedText.Static(text)     => text
            case ResolvedText.Reactive(source) => source()
      })

/** What a leading text argument may be (8.1 D2, 8.5): a `String`, a holder of one, a translatable message, a holder of
  * one; and a holder of anything that is one of these. scala-jfx's `TextValue` on Property; a message is translated
  * by the root's `I18nRuntime` (6.6), which the component in scope reaches, so resolving takes that component.
  */
trait TextValue[-T]:
  def resolve(value: T)(using owner: AbstractComponent): ResolvedText

  /** The text as one holder (1.x `asReadOnlyProperty`): a plain value in a holder of its own. For an API that stores a
    * text, a window's title or a notification's message, and follows it.
    */
  final def asReadOnlyProperty(value: T)(using owner: AbstractComponent): ReadOnlyProperty[String] =
    resolve(value) match
      case ResolvedText.Static(text)     => Property(text)
      case ResolvedText.Reactive(source) => source

object TextValue extends LowPriorityTextValues:

  def asReadOnlyProperty[T](value: T)(using tv: TextValue[T], owner: AbstractComponent): ReadOnlyProperty[String] =
    tv.asReadOnlyProperty(value)

  /** Writes a plain value once, or owns a subscription that writes each value of a holder (9.1, M1). */
  def applyTo[T](value: T)(setText: String => Unit)(using tv: TextValue[T], owner: AbstractComponent): Subscription =
    owner.checkAlive("TextValue.applyTo")
    tv.resolve(value) match
      case ResolvedText.Static(text) =>
        setText(text)
        Subscription.empty
      case ResolvedText.Reactive(source) =>
        owner.own(source.observe(v => setText(if v == null then "" else v)))

  given string: TextValue[String] with
    def resolve(value: String)(using owner: AbstractComponent): ResolvedText =
      ResolvedText.Static(if value == null then "" else value)

  given stringProperty: TextValue[ReadOnlyProperty[String]] with
    def resolve(value: ReadOnlyProperty[String])(using owner: AbstractComponent): ResolvedText =
      ResolvedText.Reactive(value)

  /** A message follows the tree's locale; in a tree without catalogues it is a plain value. */
  given message: TextValue[RuntimeMessage] with
    def resolve(value: RuntimeMessage)(using owner: AbstractComponent): ResolvedText =
      val i18n = owner.environment.i18n
      if i18n eq I18nRuntime.Identity then ResolvedText.Static(i18n.resolveNow(value))
      else ResolvedText.Reactive(i18n.text(value))

  /** A holder of messages: one derived value that reads the holder and the locale. */
  given messageProperty: TextValue[ReadOnlyProperty[RuntimeMessage]] with
    def resolve(value: ReadOnlyProperty[RuntimeMessage])(using owner: AbstractComponent): ResolvedText =
      val i18n = owner.environment.i18n
      ResolvedText.Reactive(computed {
        val next = value()
        if next == null then "" else i18n.translate(next)
      })
