package com.anjunar.scalaee.ui.javafx.dsl

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.property.javafx.asObservable
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.component.RegionComponent
import com.anjunar.scalaee.ui.javafx.fx.{FxDoubleSource, FxThreadGuard}
import javafx.beans.Observable
import javafx.beans.value.ObservableValue
import javafx.geometry.Insets
import javafx.scene.{layout as jfxl}

object RegionDsl {

  /** Current laid-out width of the region, e.g. to fit an image into its container. */
  def regionWidth[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< RegionComponent[?]): javafx.beans.value.ObservableDoubleValue =
    ev(scope).regionNode.widthProperty()

  /** Current laid-out height of the region. */
  def regionHeight[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< RegionComponent[?]): javafx.beans.value.ObservableDoubleValue =
    ev(scope).regionNode.heightProperty()

  // --- prefWidth / prefHeight ---

  def prefWidth[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Double =
    ev(scope).regionNode.getPrefWidth

  def prefWidth_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val r = ev(scope).regionNode
    FxThreadGuard.checkNodeMutation(r, "prefWidth")
    r.setPrefWidth(value)
  }

  def prefWidth_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< RegionComponent[?], src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val r = comp.regionNode
          FxThreadGuard.checkNodeMutation(r, "prefWidth")
          r.setPrefWidth(v)
        }
      }
    }
  }

  def prefHeight[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Double =
    ev(scope).regionNode.getPrefHeight

  def prefHeight_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val r = ev(scope).regionNode
    FxThreadGuard.checkNodeMutation(r, "prefHeight")
    r.setPrefHeight(value)
  }

  def prefHeight_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< RegionComponent[?], src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val r = comp.regionNode
          FxThreadGuard.checkNodeMutation(r, "prefHeight")
          r.setPrefHeight(v)
        }
      }
    }
  }

  // --- minWidth / minHeight ---

  def minWidth[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Double =
    ev(scope).regionNode.getMinWidth

  def minWidth_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val r = ev(scope).regionNode
    FxThreadGuard.checkNodeMutation(r, "minWidth")
    r.setMinWidth(value)
  }

  def minWidth_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< RegionComponent[?], src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val r = comp.regionNode
          FxThreadGuard.checkNodeMutation(r, "minWidth")
          r.setMinWidth(v)
        }
      }
    }
  }

  def minHeight[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Double =
    ev(scope).regionNode.getMinHeight

  def minHeight_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val r = ev(scope).regionNode
    FxThreadGuard.checkNodeMutation(r, "minHeight")
    r.setMinHeight(value)
  }

  def minHeight_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< RegionComponent[?], src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val r = comp.regionNode
          FxThreadGuard.checkNodeMutation(r, "minHeight")
          r.setMinHeight(v)
        }
      }
    }
  }

  // --- maxWidth / maxHeight ---

  def maxWidth[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Double =
    ev(scope).regionNode.getMaxWidth

  def maxWidth_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val r = ev(scope).regionNode
    FxThreadGuard.checkNodeMutation(r, "maxWidth")
    r.setMaxWidth(value)
  }

  def maxWidth_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< RegionComponent[?], src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val r = comp.regionNode
          FxThreadGuard.checkNodeMutation(r, "maxWidth")
          r.setMaxWidth(v)
        }
      }
    }
  }

  def maxHeight[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Double =
    ev(scope).regionNode.getMaxHeight

  def maxHeight_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val r = ev(scope).regionNode
    FxThreadGuard.checkNodeMutation(r, "maxHeight")
    r.setMaxHeight(value)
  }

  def maxHeight_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< RegionComponent[?], src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val r = comp.regionNode
          FxThreadGuard.checkNodeMutation(r, "maxHeight")
          r.setMaxHeight(v)
        }
      }
    }
  }

  // --- padding / background / border / snapToPixel ---

  def padding[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Insets =
    Option(ev(scope).regionNode.getPadding).getOrElse(Insets.EMPTY)

  def padding_=[C <: AbstractComponent](value: Insets)(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val r = ev(scope).regionNode
    FxThreadGuard.checkNodeMutation(r, "padding")
    r.setPadding(if (value == null) Insets.EMPTY else value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def padding_=[C <: AbstractComponent](value: ReadOnlyProperty[Insets])(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit =
    padding_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def padding_=[C <: AbstractComponent](value: ObservableValue[Insets])(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      value.subscribe { v =>
        if (!comp.isDisposed) {
          val r = comp.regionNode
          FxThreadGuard.checkNodeMutation(r, "padding")
          r.setPadding(if (v == null) Insets.EMPTY else v)
        }
      }
    }
  }

  def background[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< RegionComponent[?]): jfxl.Background | Null =
    ev(scope).regionNode.getBackground

  def background_=[C <: AbstractComponent](value: jfxl.Background | Null)(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val r = ev(scope).regionNode
    FxThreadGuard.checkNodeMutation(r, "background")
    r.setBackground(value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def background_=[C <: AbstractComponent](value: ReadOnlyProperty[jfxl.Background])(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit =
    background_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def background_=[C <: AbstractComponent](value: ObservableValue[jfxl.Background])(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      value.subscribe { v =>
        if (!comp.isDisposed) {
          val r = comp.regionNode
          FxThreadGuard.checkNodeMutation(r, "background")
          r.setBackground(v)
        }
      }
    }
  }

  def border[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< RegionComponent[?]): jfxl.Border | Null =
    ev(scope).regionNode.getBorder

  def border_=[C <: AbstractComponent](value: jfxl.Border | Null)(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val r = ev(scope).regionNode
    FxThreadGuard.checkNodeMutation(r, "border")
    r.setBorder(value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def border_=[C <: AbstractComponent](value: ReadOnlyProperty[jfxl.Border])(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit =
    border_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def border_=[C <: AbstractComponent](value: ObservableValue[jfxl.Border])(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      value.subscribe { v =>
        if (!comp.isDisposed) {
          val r = comp.regionNode
          FxThreadGuard.checkNodeMutation(r, "border")
          r.setBorder(v)
        }
      }
    }
  }

  def snapToPixel[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Boolean =
    ev(scope).regionNode.isSnapToPixel

  def snapToPixel_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< RegionComponent[?]): Unit = {
    val r = ev(scope).regionNode
    FxThreadGuard.checkNodeMutation(r, "snapToPixel")
    r.setSnapToPixel(value)
  }
}
