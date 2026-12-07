package com.anjunar.scalaee.ui.javafx.dsl

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.javafx.component.NodeComponent
import com.anjunar.scalaee.ui.javafx.fx.FxBooleanSource
import javafx.beans.Observable

object StyleClassDsl {

  private val WhitespacePattern = "\\s+".r

  def addClass[C <: AbstractComponent](name: String)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit =
    ev(scope).addStyleClass(name)

  def removeClass[C <: AbstractComponent](name: String)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit =
    ev(scope).removeStyleClass(name)

  def classes[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Seq[String] =
    ev(scope).getUserStyleClasses

  def classes_=[C <: AbstractComponent](values: Seq[String])(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit =
    ev(scope).setUserStyleClasses(values)

  def classes_=[C <: AbstractComponent](value: String)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val parsed =
      if (value == null || value.trim.isEmpty) Seq.empty
      else WhitespacePattern.split(value.trim).filter(_.nonEmpty).toVector
    ev(scope).setUserStyleClasses(parsed)
  }

  def classIf[C <: AbstractComponent, S <: Observable](name: String, condition: S)(using
      scope: C
  )(using ev: C <:< NodeComponent[?], src: FxBooleanSource[S]): Unit =
    ev(scope).bindStyleClassCondition(name, condition)
}
