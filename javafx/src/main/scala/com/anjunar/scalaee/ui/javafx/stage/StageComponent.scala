package com.anjunar.scalaee.ui.javafx.stage

import com.anjunar.scalaee.property.javafx.{asFxBooleanProperty, asFxDoubleProperty}
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.{AbstractComponent, ChildHost, HostNode, Runtime}
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxDoubleSource, FxThreadGuard}
import javafx.beans.{Observable, property as jfxp}
import javafx.beans.property.ReadOnlyDoubleProperty
import javafx.event.EventHandler
import javafx.stage.{Stage as JfxStage, StageStyle, WindowEvent}
import javafx.util.Subscription

final class StageHostNode(val stage: JfxStage) extends HostNode {
  override def underlying: JfxStage = stage
}

/** Single-use lifecycle wrapper around `javafx.stage.Stage` (§3.6). Uses
  * `addEventHandler(WindowEvent.WINDOW_HIDDEN, ...)` and never occupies `setOnHidden`.
  */
class StageComponent(
    existingStage: Option[JfxStage] = None,
    stageStyle: StageStyle = StageStyle.DECORATED,
    onUnmountedCallback: StageComponent => Unit = _ => ()
) extends AbstractComponent
    with ChildHost {

  private var stageRef: JfxStage | Null                   = null
  private var hiddenHandler: EventHandler[WindowEvent] | Null = null

  final def stage: JfxStage = {
    checkAlive("stage")
    Option(stageRef).getOrElse(
      throw new IllegalStateException("StageComponent has not been mounted yet.")
    )
  }

  override final def isVirtual: Boolean = false

  override private[ui] final def createHostNode(): HostNode = {
    FxThreadGuard.requireFxThread("Stage creation")
    val st = existingStage.getOrElse(new JfxStage(stageStyle))
    stageRef = st

    val listener: EventHandler[WindowEvent] = _ => {
      if (isBound && !isDisposed) {
        Runtime.unmount(this)
      }
    }
    hiddenHandler = listener
    st.addEventHandler(WindowEvent.WINDOW_HIDDEN, listener)

    new StageHostNode(st)
  }

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    child match {
      case sh: SceneHostNode =>
        val st = stage
        if (st.getScene != null && (st.getScene ne sh.scene)) {
          throw new IllegalStateException("StageComponent already has a mounted Scene.")
        }
        st.setScene(sh.scene)
      case other =>
        throw new IllegalArgumentException(
          s"StageComponent accepts only scene { ... }, got '${other.underlying.getClass.getSimpleName}'."
        )
    }

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = ()

  override private[ui] def detachChild(child: HostNode): Unit =
    child match {
      case sh: SceneHostNode if stageRef != null && (stageRef.getScene eq sh.scene) =>
        stageRef.setScene(null)
      case _ => ()
    }

  override protected def onDispose(): Unit = {
    super.onDispose()
    val st = stageRef
    val h  = hiddenHandler
    hiddenHandler = null
    stageRef = null
    try {
      if (st != null) {
        if (h != null) st.removeEventHandler(WindowEvent.WINDOW_HIDDEN, h)
        if (st.isShowing) st.hide()
      }
    } finally {
      onUnmountedCallback(this)
    }
  }
}

object StageComponent {

  /** Runs `attach` for the window that shows `scope`, now or as soon as the scene gets one; the
    * returned subscription is released when `scope` unmounts or the scene moves to another window.
    */
  private def withWindow(scope: AbstractComponent)(attach: javafx.stage.Window => Subscription): Unit =
    SceneComponent.enclosing(scope).foreach { sc =>
      var current = Subscription.EMPTY
      def bind(window: javafx.stage.Window | Null): Unit = {
        current.unsubscribe()
        current = if (window == null || scope.isDisposed) Subscription.EMPTY else attach(window)
      }
      val scene = sc.scene
      bind(scene.getWindow)
      val watch = scene.windowProperty().subscribe((_, next) => bind(next))
      scope.ownFx(() => { watch.unsubscribe(); current.unsubscribe() })
    }

  /** Closes the window that shows the current component (a detached child unmounts with it). */
  def closeWindow()(using scope: AbstractComponent): Unit =
    SceneComponent.enclosing(scope).flatMap(sc => Option(sc.scene.getWindow)).foreach(_.hide())

  /** Brings the window that shows the current component to the front and focuses it. */
  def toFront()(using scope: AbstractComponent): Unit =
    SceneComponent.enclosing(scope).flatMap(sc => Option(sc.scene.getWindow)).foreach {
      case stage: JfxStage =>
        if (stage.isIconified) stage.setIconified(false)
        stage.toFront()
        stage.requestFocus()
      case window => window.requestFocus()
    }

  /** Asks `allow` before the user closes the window that shows the current component; `false`
    * keeps the window open (e.g. for unsaved changes).
    */
  def onWindowCloseRequest(allow: () => Boolean)(using scope: AbstractComponent): Unit =
    withWindow(scope) { window =>
      val filter: EventHandler[WindowEvent] = event => if (!scope.isDisposed && !allow()) event.consume()
      window.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, filter)
      () => window.removeEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, filter)
    }

  /** Tells `handler` whenever the window that shows the current component gains or loses focus. */
  def onWindowFocus(handler: Boolean => Unit)(using scope: AbstractComponent): Unit =
    withWindow(scope) { window =>
      window.focusedProperty().subscribe((_, focused) => if (!scope.isDisposed) handler(focused))
    }

  def stageTitle[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< StageComponent): String =
    Option(ev(scope).stage.getTitle).getOrElse("")

  def stageTitle_=[C <: AbstractComponent, T](value: T)(using
      scope: C
  )(using ev: C <:< StageComponent, tv: FxTextValue[T]): Unit = {
    val sc = ev(scope)
    FxTextValue.applyTo(value) { txt =>
      if (!sc.isDisposed) sc.stage.setTitle(txt)
    }(using tv, sc)
  }

  def stageWidth[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< StageComponent): Double =
    ev(scope).stage.getWidth

  def stageWidth_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< StageComponent): Unit =
    ev(scope).stage.setWidth(value)

  def stageWidth_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< StageComponent, src: FxDoubleSource[S]): Unit = {
    val sc = ev(scope)
    sc.ownFx(src.observe(value)(v => if (!sc.isDisposed) sc.stage.setWidth(v)))
  }

  def stageHeight[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< StageComponent): Double =
    ev(scope).stage.getHeight

  def stageHeight_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< StageComponent): Unit =
    ev(scope).stage.setHeight(value)

  def stageHeight_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< StageComponent, src: FxDoubleSource[S]): Unit = {
    val sc = ev(scope)
    sc.ownFx(src.observe(value)(v => if (!sc.isDisposed) sc.stage.setHeight(v)))
  }

  def resizable[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< StageComponent): Boolean =
    ev(scope).stage.isResizable

  def resizable_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< StageComponent): Unit =
    ev(scope).stage.setResizable(value)

  def resizable_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< StageComponent, src: FxBooleanSource[S]): Unit = {
    val sc = ev(scope)
    sc.ownFx(src.observe(value)(v => if (!sc.isDisposed) sc.stage.setResizable(v)))
  }

  def alwaysOnTop[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< StageComponent): Boolean =
    ev(scope).stage.isAlwaysOnTop

  def alwaysOnTop_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< StageComponent): Unit =
    ev(scope).stage.setAlwaysOnTop(value)

  def stageX[C <: AbstractComponent](using scope: C)(using ev: C <:< StageComponent): Double =
    ev(scope).stage.getX

  def stageX_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< StageComponent): Unit =
    if (!value.isNaN && !value.isInfinite) ev(scope).stage.setX(value)

  def stageX_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< StageComponent, src: FxDoubleSource[S]): Unit = {
    val sc = ev(scope)
    sc.ownFx(src.observe(value) { v =>
      if (!sc.isDisposed && !v.isNaN && !v.isInfinite) sc.stage.setX(v)
    })
  }

  def stageY[C <: AbstractComponent](using scope: C)(using ev: C <:< StageComponent): Double =
    ev(scope).stage.getY

  def stageY_=[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< StageComponent): Unit =
    if (!value.isNaN && !value.isInfinite) ev(scope).stage.setY(value)

  def stageY_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< StageComponent, src: FxDoubleSource[S]): Unit = {
    val sc = ev(scope)
    sc.ownFx(src.observe(value) { v =>
      if (!sc.isDisposed && !v.isNaN && !v.isInfinite) sc.stage.setY(v)
    })
  }

  def maximized[C <: AbstractComponent](using scope: C)(using ev: C <:< StageComponent): Boolean =
    ev(scope).stage.isMaximized

  def maximized_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< StageComponent): Unit =
    ev(scope).stage.setMaximized(value)

  def maximized_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< StageComponent, src: FxBooleanSource[S]): Unit = {
    val sc = ev(scope)
    sc.ownFx(src.observe(value)(v => if (!sc.isDisposed) sc.stage.setMaximized(v)))
  }

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindStageX[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[Double])(using
      scope: C
  )(using ev: C <:< StageComponent): Subscription =
    bindStageX[C](prop.asFxDoubleProperty(using FxBridgeScope.componentScope(using scope)))

  def bindStageX[C <: AbstractComponent](prop: jfxp.Property[Number])(using
      scope: C
  )(using ev: C <:< StageComponent): Subscription = {
    val sc = ev(scope)
    val st = sc.stage
    bindStageMetric(sc, st, st.xProperty(), v => !v.isNaN && !v.isInfinite, st.setX, prop)
  }

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindStageY[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[Double])(using
      scope: C
  )(using ev: C <:< StageComponent): Subscription =
    bindStageY[C](prop.asFxDoubleProperty(using FxBridgeScope.componentScope(using scope)))

  def bindStageY[C <: AbstractComponent](prop: jfxp.Property[Number])(using
      scope: C
  )(using ev: C <:< StageComponent): Subscription = {
    val sc = ev(scope)
    val st = sc.stage
    bindStageMetric(sc, st, st.yProperty(), v => !v.isNaN && !v.isInfinite, st.setY, prop)
  }

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindStageWidth[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[Double])(using
      scope: C
  )(using ev: C <:< StageComponent): Subscription =
    bindStageWidth[C](prop.asFxDoubleProperty(using FxBridgeScope.componentScope(using scope)))

  def bindStageWidth[C <: AbstractComponent](prop: jfxp.Property[Number])(using
      scope: C
  )(using ev: C <:< StageComponent): Subscription = {
    val sc = ev(scope)
    val st = sc.stage
    bindStageMetric(sc, st, st.widthProperty(), v => !v.isNaN && !v.isInfinite && v > 0.0, st.setWidth, prop)
  }

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindStageHeight[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[Double])(using
      scope: C
  )(using ev: C <:< StageComponent): Subscription =
    bindStageHeight[C](prop.asFxDoubleProperty(using FxBridgeScope.componentScope(using scope)))

  def bindStageHeight[C <: AbstractComponent](prop: jfxp.Property[Number])(using
      scope: C
  )(using ev: C <:< StageComponent): Subscription = {
    val sc = ev(scope)
    val st = sc.stage
    bindStageMetric(sc, st, st.heightProperty(), v => !v.isNaN && !v.isInfinite && v > 0.0, st.setHeight, prop)
  }

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindStageMaximized[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[Boolean])(using
      scope: C
  )(using ev: C <:< StageComponent): Subscription =
    bindStageMaximized[C](prop.asFxBooleanProperty(using FxBridgeScope.componentScope(using scope)))

  def bindStageMaximized[C <: AbstractComponent](prop: jfxp.Property[java.lang.Boolean])(using
      scope: C
  )(using ev: C <:< StageComponent): Subscription = {
    val sc      = ev(scope)
    val st      = sc.stage
    var syncing = false

    val initial = java.lang.Boolean.TRUE.equals(prop.getValue)
    st.setMaximized(initial)

    val fromProp = prop.subscribe { (_: java.lang.Boolean, next: java.lang.Boolean) =>
      if (!syncing && !sc.isDisposed) {
        syncing = true
        try st.setMaximized(java.lang.Boolean.TRUE.equals(next))
        finally syncing = false
      }
    }
    val fromStage = st.maximizedProperty().subscribe { (_: java.lang.Boolean, next: java.lang.Boolean) =>
      if (!syncing && !sc.isDisposed) {
        syncing = true
        try prop.setValue(java.lang.Boolean.valueOf(java.lang.Boolean.TRUE.equals(next)))
        finally syncing = false
      }
    }
    sc.ownFx(Subscription.combine(fromProp, fromStage))
  }

  def stageXProperty[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< StageComponent): jfxp.DoubleProperty = {
    val st   = ev(scope).stage
    val init = if (st.getX.isNaN) 0.0 else st.getX
    val prop = new jfxp.SimpleDoubleProperty(init)
    bindStageX(prop)
    prop
  }

  def stageYProperty[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< StageComponent): jfxp.DoubleProperty = {
    val st   = ev(scope).stage
    val init = if (st.getY.isNaN) 0.0 else st.getY
    val prop = new jfxp.SimpleDoubleProperty(init)
    bindStageY(prop)
    prop
  }

  def stageWidthProperty[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< StageComponent): jfxp.DoubleProperty = {
    val st   = ev(scope).stage
    val init = if (st.getWidth.isNaN || st.getWidth <= 0.0) 0.0 else st.getWidth
    val prop = new jfxp.SimpleDoubleProperty(init)
    bindStageWidth(prop)
    prop
  }

  def stageHeightProperty[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< StageComponent): jfxp.DoubleProperty = {
    val st   = ev(scope).stage
    val init = if (st.getHeight.isNaN || st.getHeight <= 0.0) 0.0 else st.getHeight
    val prop = new jfxp.SimpleDoubleProperty(init)
    bindStageHeight(prop)
    prop
  }

  def stageMaximizedProperty[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< StageComponent): jfxp.BooleanProperty = {
    val st   = ev(scope).stage
    val prop = new jfxp.SimpleBooleanProperty(st.isMaximized)
    bindStageMaximized(prop)
    prop
  }

  private def bindStageMetric(
      owner: StageComponent,
      st: JfxStage,
      stageReadOnly: ReadOnlyDoubleProperty,
      isValid: Double => Boolean,
      applyToStage: Double => Unit,
      prop: jfxp.Property[Number]
  ): Subscription = {
    owner.checkAlive("bindStageMetric")
    var syncing = false

    def numOf(n: Number | Null): Double =
      if (n == null) Double.NaN else n.doubleValue()

    val init = numOf(prop.getValue)
    if (isValid(init) && !st.isMaximized) {
      applyToStage(init)
    } else {
      val current = stageReadOnly.get()
      if (isValid(current) && !st.isMaximized) {
        prop.setValue(java.lang.Double.valueOf(current))
      }
    }

    val fromProp = prop.subscribe { (_: Number, next: Number) =>
      if (!syncing && !owner.isDisposed) {
        val d = numOf(next)
        if (isValid(d) && !st.isMaximized) {
          syncing = true
          try applyToStage(d)
          finally syncing = false
        }
      }
    }

    val fromStage = stageReadOnly.subscribe { (_: Number, next: Number) =>
      if (!syncing && !owner.isDisposed && !st.isMaximized) {
        val d = numOf(next)
        if (isValid(d)) {
          syncing = true
          try prop.setValue(java.lang.Double.valueOf(d))
          finally syncing = false
        }
      }
    }

    owner.ownFx(Subscription.combine(fromProp, fromStage))
  }
}
