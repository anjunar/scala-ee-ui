package com.anjunar.scalaee.ui.javafx.dsl

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.property.javafx.asObservable
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.component.NodeComponent
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxDoubleSource, FxThreadGuard}
import javafx.beans.Observable
import javafx.beans.value.ObservableValue
import javafx.scene.{AccessibleRole, Cursor as JfxCursor, Node}

object NodeDsl {

  type FxNodeOf[C] <: Node = C match {
    case NodeComponent[n] => n
  }

  /** Typed escape hatch providing direct access to the underlying JavaFX Node `N` while enforcing
    * the compile-time Innermost Rule.
    */
  def configure[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?])(f: FxNodeOf[C] => Unit): Unit = {
    val comp = ev(scope)
    val n    = comp.node
    FxThreadGuard.checkNodeMutation(n, "configure")
    f(n.asInstanceOf[FxNodeOf[C]])
  }

  // --- id ---

  def id[C <: AbstractComponent](using scope: C)(using ev: C <:< NodeComponent[?]): String =
    Option(ev(scope).node.getId).getOrElse("")

  def id_=[C <: AbstractComponent](value: String)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "id")
    n.setId(value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def id_=[C <: AbstractComponent](value: ReadOnlyProperty[String])(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit =
    id_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def id_=[C <: AbstractComponent](value: ObservableValue[String])(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      value.subscribe { v =>
        if (!comp.isDisposed) {
          val n = comp.node
          FxThreadGuard.checkNodeMutation(n, "id")
          n.setId(v)
        }
      }
    }
  }

  // --- visible / managed / visibleAndManaged ---

  def visible[C <: AbstractComponent](using scope: C)(using ev: C <:< NodeComponent[?]): Boolean =
    ev(scope).node.isVisible

  def visible_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "visible")
    n.setVisible(value)
  }

  def visible_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< NodeComponent[?], src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val n = comp.node
          FxThreadGuard.checkNodeMutation(n, "visible")
          n.setVisible(v)
        }
      }
    }
  }

  def managed[C <: AbstractComponent](using scope: C)(using ev: C <:< NodeComponent[?]): Boolean =
    ev(scope).node.isManaged

  def managed_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "managed")
    n.setManaged(value)
  }

  def managed_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< NodeComponent[?], src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val n = comp.node
          FxThreadGuard.checkNodeMutation(n, "managed")
          n.setManaged(v)
        }
      }
    }
  }

  def visibleAndManaged[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Boolean = {
    val n = ev(scope).node
    n.isVisible && n.isManaged
  }

  def visibleAndManaged_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "visibleAndManaged")
    n.setVisible(value)
    n.setManaged(value)
  }

  def visibleAndManaged_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< NodeComponent[?], src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val n = comp.node
          FxThreadGuard.checkNodeMutation(n, "visibleAndManaged")
          n.setVisible(v)
          n.setManaged(v)
        }
      }
    }
  }

  // --- disable ---

  def disable[C <: AbstractComponent](using scope: C)(using ev: C <:< NodeComponent[?]): Boolean =
    ev(scope).node.isDisable

  def disable_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "disable")
    n.setDisable(value)
  }

  def disable_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< NodeComponent[?], src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val n = comp.node
          FxThreadGuard.checkNodeMutation(n, "disable")
          n.setDisable(v)
        }
      }
    }
  }

  // --- opacity ---

  def opacity[C <: AbstractComponent](using scope: C)(using ev: C <:< NodeComponent[?]): Double =
    ev(scope).node.getOpacity

  def opacity_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "opacity")
    n.setOpacity(value)
  }

  def opacity_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< NodeComponent[?], src: FxDoubleSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val n = comp.node
          FxThreadGuard.checkNodeMutation(n, "opacity")
          n.setOpacity(v)
        }
      }
    }
  }

  // --- mouseTransparent / pickOnBounds / focusTraversable / viewOrder / cursor ---

  def mouseTransparent[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Boolean =
    ev(scope).node.isMouseTransparent

  def mouseTransparent_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "mouseTransparent")
    n.setMouseTransparent(value)
  }

  def mouseTransparent_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< NodeComponent[?], src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val n = comp.node
          FxThreadGuard.checkNodeMutation(n, "mouseTransparent")
          n.setMouseTransparent(v)
        }
      }
    }
  }

  def pickOnBounds[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Boolean =
    ev(scope).node.isPickOnBounds

  def pickOnBounds_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "pickOnBounds")
    n.setPickOnBounds(value)
  }

  def focusTraversable[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Boolean =
    ev(scope).node.isFocusTraversable

  def focusTraversable_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "focusTraversable")
    n.setFocusTraversable(value)
  }

  def focusTraversable_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< NodeComponent[?], src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      src.observe(value) { v =>
        if (!comp.isDisposed) {
          val n = comp.node
          FxThreadGuard.checkNodeMutation(n, "focusTraversable")
          n.setFocusTraversable(v)
        }
      }
    }
  }

  // --- focus ---

  def focused[C <: AbstractComponent](using scope: C)(using ev: C <:< NodeComponent[?]): Boolean =
    ev(scope).node.isFocused

  /** Moves the keyboard focus to this node; ignored once the component is disposed. */
  def requestFocus[C <: AbstractComponent]()(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val comp = ev(scope)
    if (!comp.isDisposed) {
      val n = comp.node
      FxThreadGuard.checkNodeMutation(n, "requestFocus")
      n.requestFocus()
    }
  }

  /** Moves the keyboard focus to this node as soon as it belongs to a scene, right away if it does
    * already. For content that is built before it is attached, e.g. inside a dynamic block.
    */
  def requestFocusWhenShown[C <: AbstractComponent]()(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val comp = ev(scope)
    if (!comp.isDisposed) {
      val n = comp.node
      FxThreadGuard.checkNodeMutation(n, "requestFocus")
      if (n.getScene != null) n.requestFocus()
      else {
        var attached = Option.empty[javafx.util.Subscription]
        val pending = n.sceneProperty().subscribe { (scene: javafx.scene.Scene) =>
          if (scene != null) {
            attached.foreach(_.unsubscribe())
            if (!comp.isDisposed) n.requestFocus()
          }
        }
        attached = Some(pending)
        comp.ownFx(pending)
      }
    }
  }

  def viewOrder[C <: AbstractComponent](using scope: C)(using ev: C <:< NodeComponent[?]): Double =
    ev(scope).node.getViewOrder

  def viewOrder_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "viewOrder")
    n.setViewOrder(value)
  }

  def cursor[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): JfxCursor | Null =
    ev(scope).node.getCursor

  def cursor_=[C <: AbstractComponent](value: JfxCursor)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "cursor")
    n.setCursor(value)
  }

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def cursor_=[C <: AbstractComponent](value: ReadOnlyProperty[JfxCursor])(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit =
    cursor_=[C](value.asObservable(using FxBridgeScope.componentScope(using scope)))

  def cursor_=[C <: AbstractComponent](value: ObservableValue[JfxCursor])(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val comp = ev(scope)
    comp.ownFx {
      value.subscribe { v =>
        if (!comp.isDisposed) {
          val n = comp.node
          FxThreadGuard.checkNodeMutation(n, "cursor")
          n.setCursor(v)
        }
      }
    }
  }

  // --- Accessibility ---

  def accessibleText[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): String =
    Option(ev(scope).node.getAccessibleText).getOrElse("")

  def accessibleText_=[C <: AbstractComponent, T](value: T)(using
      scope: C
  )(using ev: C <:< NodeComponent[?], tv: FxTextValue[T]): Unit = {
    val comp = ev(scope)
    FxTextValue.applyTo(value) { txt =>
      if (!comp.isDisposed) {
        val n = comp.node
        FxThreadGuard.checkNodeMutation(n, "accessibleText")
        n.setAccessibleText(txt)
      }
    }(using tv, comp)
  }

  def accessibleHelp[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): String =
    Option(ev(scope).node.getAccessibleHelp).getOrElse("")

  def accessibleHelp_=[C <: AbstractComponent, T](value: T)(using
      scope: C
  )(using ev: C <:< NodeComponent[?], tv: FxTextValue[T]): Unit = {
    val comp = ev(scope)
    FxTextValue.applyTo(value) { txt =>
      if (!comp.isDisposed) {
        val n = comp.node
        FxThreadGuard.checkNodeMutation(n, "accessibleHelp")
        n.setAccessibleHelp(txt)
      }
    }(using tv, comp)
  }

  def accessibleRole[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): AccessibleRole | Null =
    ev(scope).node.getAccessibleRole

  def accessibleRole_=[C <: AbstractComponent](value: AccessibleRole)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "accessibleRole")
    n.setAccessibleRole(value)
  }
}
