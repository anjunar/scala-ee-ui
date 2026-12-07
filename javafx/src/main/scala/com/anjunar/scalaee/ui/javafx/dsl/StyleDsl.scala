package com.anjunar.scalaee.ui.javafx.dsl

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.property.javafx.asObservable
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.component.NodeComponent
import javafx.beans.value.ObservableValue

final class StyleProxy private[dsl] (private[dsl] val component: NodeComponent[?])

object StyleDsl {

  def style[C <: AbstractComponent](init: StyleProxy ?=> Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val target = ev(scope)
    val proxy  = new StyleProxy(target)
    target.withStyleBatch {
      init(using proxy)
    }
  }

  def css(name: String)(using proxy: StyleProxy): String =
    proxy.component.getInlineStyle(name).getOrElse("")

  def css(name: String, value: String)(using proxy: StyleProxy): Unit =
    proxy.component.putInlineStyle(name, value)

  def css(name: String, value: ObservableValue[String])(using proxy: StyleProxy): Unit = {
    val comp = proxy.component
    comp.ownFx {
      value.subscribe { next =>
        if (!comp.isDisposed) {
          if (next == null || next.trim.isEmpty) comp.removeInlineStyle(name)
          else comp.putInlineStyle(name, next)
        }
      }
    }
  }

  def clearCss(name: String)(using proxy: StyleProxy): Unit =
    proxy.component.removeInlineStyle(name)

  // --- Common JavaFX CSS properties (-fx-*) ---

  def backgroundColor(using StyleProxy): String                             = css("-fx-background-color")
  def backgroundColor_=(v: String)(using StyleProxy): Unit                  = css("-fx-background-color", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def backgroundColor_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    backgroundColor_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def backgroundColor_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-background-color", v)

  def backgroundRadius(using StyleProxy): String                             = css("-fx-background-radius")
  def backgroundRadius_=(v: String)(using StyleProxy): Unit                  = css("-fx-background-radius", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def backgroundRadius_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    backgroundRadius_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def backgroundRadius_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-background-radius", v)

  def backgroundInsets(using StyleProxy): String                             = css("-fx-background-insets")
  def backgroundInsets_=(v: String)(using StyleProxy): Unit                  = css("-fx-background-insets", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def backgroundInsets_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    backgroundInsets_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def backgroundInsets_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-background-insets", v)

  def borderColor(using StyleProxy): String                             = css("-fx-border-color")
  def borderColor_=(v: String)(using StyleProxy): Unit                  = css("-fx-border-color", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def borderColor_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    borderColor_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def borderColor_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-border-color", v)

  def borderWidth(using StyleProxy): String                             = css("-fx-border-width")
  def borderWidth_=(v: String)(using StyleProxy): Unit                  = css("-fx-border-width", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def borderWidth_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    borderWidth_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def borderWidth_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-border-width", v)

  def borderRadius(using StyleProxy): String                             = css("-fx-border-radius")
  def borderRadius_=(v: String)(using StyleProxy): Unit                  = css("-fx-border-radius", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def borderRadius_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    borderRadius_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def borderRadius_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-border-radius", v)

  def textFill(using StyleProxy): String                             = css("-fx-text-fill")
  def textFill_=(v: String)(using StyleProxy): Unit                  = css("-fx-text-fill", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def textFill_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    textFill_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def textFill_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-text-fill", v)

  def fontSize(using StyleProxy): String                             = css("-fx-font-size")
  def fontSize_=(v: String)(using StyleProxy): Unit                  = css("-fx-font-size", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fontSize_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    fontSize_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def fontSize_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-font-size", v)

  def fontWeight(using StyleProxy): String                             = css("-fx-font-weight")
  def fontWeight_=(v: String)(using StyleProxy): Unit                  = css("-fx-font-weight", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fontWeight_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    fontWeight_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def fontWeight_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-font-weight", v)

  def fontFamily(using StyleProxy): String                             = css("-fx-font-family")
  def fontFamily_=(v: String)(using StyleProxy): Unit                  = css("-fx-font-family", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fontFamily_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    fontFamily_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def fontFamily_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-font-family", v)

  def fontStyle(using StyleProxy): String                             = css("-fx-font-style")
  def fontStyle_=(v: String)(using StyleProxy): Unit                  = css("-fx-font-style", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fontStyle_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    fontStyle_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def fontStyle_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-font-style", v)

  def fxPadding(using StyleProxy): String                             = css("-fx-padding")
  def fxPadding_=(v: String)(using StyleProxy): Unit                  = css("-fx-padding", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fxPadding_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    fxPadding_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def fxPadding_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-padding", v)

  def fxAlignment(using StyleProxy): String                             = css("-fx-alignment")
  def fxAlignment_=(v: String)(using StyleProxy): Unit                  = css("-fx-alignment", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fxAlignment_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    fxAlignment_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def fxAlignment_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-alignment", v)

  def fxOpacity(using StyleProxy): String                             = css("-fx-opacity")
  def fxOpacity_=(v: String)(using StyleProxy): Unit                  = css("-fx-opacity", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fxOpacity_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    fxOpacity_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def fxOpacity_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-opacity", v)

  def fxCursor(using StyleProxy): String                             = css("-fx-cursor")
  def fxCursor_=(v: String)(using StyleProxy): Unit                  = css("-fx-cursor", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fxCursor_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    fxCursor_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def fxCursor_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-cursor", v)

  def fxEffect(using StyleProxy): String                             = css("-fx-effect")
  def fxEffect_=(v: String)(using StyleProxy): Unit                  = css("-fx-effect", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fxEffect_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    fxEffect_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def fxEffect_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-effect", v)

  def fxFill(using StyleProxy): String                             = css("-fx-fill")
  def fxFill_=(v: String)(using StyleProxy): Unit                  = css("-fx-fill", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fxFill_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    fxFill_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def fxFill_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-fill", v)

  def fxStroke(using StyleProxy): String                             = css("-fx-stroke")
  def fxStroke_=(v: String)(using StyleProxy): Unit                  = css("-fx-stroke", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fxStroke_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    fxStroke_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def fxStroke_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-stroke", v)

  def fxStrokeWidth(using StyleProxy): String                             = css("-fx-stroke-width")
  def fxStrokeWidth_=(v: String)(using StyleProxy): Unit                  = css("-fx-stroke-width", v)
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def fxStrokeWidth_=(v: ReadOnlyProperty[String])(using StyleProxy): Unit =
    fxStrokeWidth_=(v.asObservable(using FxBridgeScope.componentScope(using summon[StyleProxy].component)))

  def fxStrokeWidth_=(v: ObservableValue[String])(using StyleProxy): Unit = css("-fx-stroke-width", v)
}
