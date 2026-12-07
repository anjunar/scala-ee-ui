package com.anjunar.scalaee.ui.javafx.dsl

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.component.NodeComponent
import com.anjunar.scalaee.ui.javafx.fx.FxBooleanSource
import javafx.beans.Observable

object PseudoClassDsl {

  def pseudoClass[C <: AbstractComponent](name: String, active: Boolean)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit =
    ev(scope).setPseudoClass(name, active)

  def pseudoClass[C <: AbstractComponent, S <: Observable](name: String, condition: S)(using
      scope: C
  )(using ev: C <:< NodeComponent[?], src: FxBooleanSource[S]): Unit = {
    val target = ev(scope)
    target.ownFx {
      src.observe(condition) { active =>
        if (!target.isDisposed) target.setPseudoClass(name, active)
      }
    }
  }
}
