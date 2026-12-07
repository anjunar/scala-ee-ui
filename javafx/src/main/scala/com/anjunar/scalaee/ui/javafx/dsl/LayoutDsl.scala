package com.anjunar.scalaee.ui.javafx.dsl

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.property.javafx.asObservable
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.fx.FxDoubleSource
import javafx.beans.Observable
import javafx.beans.value.ObservableValue
import javafx.geometry.{Orientation, Pos}

object LayoutDsl {

  // --- spacing (HasSpacing) ---

  def spacing[C <: AbstractComponent](using scope: C)(using ev: C <:< HasSpacing): Double = {
    scope.checkAlive("spacing")
    ev(scope).getSpacingValue
  }

  def spacing_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< HasSpacing): Unit = {
    scope.checkAlive("spacing_=")
    ev(scope).setSpacingValue(value)
  }

  def spacing_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< HasSpacing, src: FxDoubleSource[S]): Unit = {
    scope.checkAlive("spacing_=")
    val target = ev(scope)
    scope.ownFx(src.observe(value)(target.setSpacingValue))
  }

  // --- alignment (HasAlignment) ---

  def alignment[C <: AbstractComponent](using scope: C)(using ev: C <:< HasAlignment): Pos = {
    scope.checkAlive("alignment")
    ev(scope).getAlignmentValue
  }

  def alignment_=[C <: AbstractComponent](value: Pos)(using
      scope: C
  )(using ev: C <:< HasAlignment): Unit = {
    scope.checkAlive("alignment_=")
    ev(scope).setAlignmentValue(value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def alignment_=[C <: AbstractComponent](value: ReadOnlyProperty[Pos])(using
      scope: C
  )(using ev: C <:< HasAlignment): Unit =
    alignment_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def alignment_=[C <: AbstractComponent](value: ObservableValue[Pos])(using
      scope: C
  )(using ev: C <:< HasAlignment): Unit = {
    scope.checkAlive("alignment_=")
    val target = ev(scope)
    scope.ownFx(value.subscribe(v => if (v != null) target.setAlignmentValue(v)))
  }

  // --- hgap / vgap (HasGaps) ---

  def hgap[C <: AbstractComponent](using scope: C)(using ev: C <:< HasGaps): Double = {
    scope.checkAlive("hgap")
    ev(scope).getHgapValue
  }

  def hgap_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< HasGaps): Unit = {
    scope.checkAlive("hgap_=")
    ev(scope).setHgapValue(value)
  }

  def hgap_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< HasGaps, src: FxDoubleSource[S]): Unit = {
    scope.checkAlive("hgap_=")
    val target = ev(scope)
    scope.ownFx(src.observe(value)(target.setHgapValue))
  }

  def vgap[C <: AbstractComponent](using scope: C)(using ev: C <:< HasGaps): Double = {
    scope.checkAlive("vgap")
    ev(scope).getVgapValue
  }

  def vgap_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< HasGaps): Unit = {
    scope.checkAlive("vgap_=")
    ev(scope).setVgapValue(value)
  }

  def vgap_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< HasGaps, src: FxDoubleSource[S]): Unit = {
    scope.checkAlive("vgap_=")
    val target = ev(scope)
    scope.ownFx(src.observe(value)(target.setVgapValue))
  }

  // --- orientation (HasOrientation) ---

  def orientation[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< HasOrientation): Orientation = {
    scope.checkAlive("orientation")
    ev(scope).getOrientationValue
  }

  def orientation_=[C <: AbstractComponent](value: Orientation)(using
      scope: C
  )(using ev: C <:< HasOrientation): Unit = {
    scope.checkAlive("orientation_=")
    ev(scope).setOrientationValue(value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def orientation_=[C <: AbstractComponent](value: ReadOnlyProperty[Orientation])(using
      scope: C
  )(using ev: C <:< HasOrientation): Unit =
    orientation_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def orientation_=[C <: AbstractComponent](value: ObservableValue[Orientation])(using
      scope: C
  )(using ev: C <:< HasOrientation): Unit = {
    scope.checkAlive("orientation_=")
    val target = ev(scope)
    scope.ownFx(value.subscribe(v => if (v != null) target.setOrientationValue(v)))
  }
}
