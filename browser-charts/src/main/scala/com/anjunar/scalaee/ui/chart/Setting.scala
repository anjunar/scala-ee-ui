package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.property.{Property, ReadOnlyProperty, Tracking}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.text.{ResolvedText, TextValue}

/** The settings of a chart, of its axes and its series. One holder stands for all of them: a chart is calculated as a
  * whole, and a chart on a server is held with every setting nobody gave.
  */
private[ui] final class ChartSettings:
  private val revision = Property(0)

  /** A tracked read of all of them. */
  def follow()(using Tracking): Unit = revision()

  def changed(): Unit = revision.set(revision.get + 1)

/** One of them: what it is not given, a value, or a holder that is followed. */
private[ui] final class Setting[V](settings: ChartSettings):
  private var given_ : Any = Setting.Nothing

  def isGiven: Boolean = given_ != Setting.Nothing

  def set(value: V | ReadOnlyProperty[V]): Unit =
    if given_ != value then
      given_ = value
      settings.changed()

  def setText[N](value: N)(using text: TextValue[N], owner: AbstractComponent)(using String =:= V): Unit =
    text.resolve(value) match
      case ResolvedText.Static(static)   => set(static.asInstanceOf[V])
      case ResolvedText.Reactive(source) => set(source.asInstanceOf[ReadOnlyProperty[V]])

  /** As it is now. */
  def or(default: => V): V = given_ match
    case Setting.Nothing             => default
    case holder: ReadOnlyProperty[?] => holder.get.asInstanceOf[V]
    case value                       => value.asInstanceOf[V]

  /** As it is, a tracked read. Of a value it is one after [[ChartSettings.follow]]. */
  def now(default: => V)(using Tracking): V = given_ match
    case Setting.Nothing             => default
    case holder: ReadOnlyProperty[?] => holder().asInstanceOf[V]
    case value                       => value.asInstanceOf[V]

private[ui] object Setting:
  private object Nothing
