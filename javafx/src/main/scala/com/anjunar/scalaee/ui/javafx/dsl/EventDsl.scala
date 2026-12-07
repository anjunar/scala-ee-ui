package com.anjunar.scalaee.ui.javafx.dsl

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.component.NodeComponent
import com.anjunar.scalaee.ui.javafx.fx.FxThreadGuard
import com.anjunar.scalaee.ui.javafx.input.KeyModifiers
import javafx.beans.property.SimpleObjectProperty
import javafx.beans.value.ObservableValue
import javafx.event.{ActionEvent, Event, EventHandler, EventType}
import javafx.scene.Scene
import javafx.scene.input.{KeyEvent, MouseButton, MouseEvent}
import javafx.stage.Window
import javafx.util.Subscription

/** Strongly-typed JavaFX event DSL. Always uses `addEventHandler`/`addEventFilter` and never
  * occupies the single `setOn...` property slots (§3.3). A handler runs in its tree's batch (9.4): what it writes reaches
  * every listener once, after it returns.
  */
object EventDsl {

  def on[E <: Event, C <: AbstractComponent](eventType: EventType[E])(
      handler: E => Unit
  )(using scope: C)(using ev: C <:< NodeComponent[?]): Subscription = {
    val comp       = ev(scope)
    val n          = comp.node
    FxThreadGuard.checkNodeMutation(n, s"on(${eventType.getName})")
    val fxHandler: EventHandler[E] = event => comp.environment.dispatch(handler(event))
    n.addEventHandler(eventType, fxHandler)
    comp.ownFx(() => n.removeEventHandler(eventType, fxHandler))
  }

  def onFilter[E <: Event, C <: AbstractComponent](eventType: EventType[E])(
      handler: E => Unit
  )(using scope: C)(using ev: C <:< NodeComponent[?]): Subscription = {
    val comp       = ev(scope)
    val n          = comp.node
    FxThreadGuard.checkNodeMutation(n, s"onFilter(${eventType.getName})")
    val fxHandler: EventHandler[E] = event => comp.environment.dispatch(handler(event))
    n.addEventFilter(eventType, fxHandler)
    comp.ownFx(() => n.removeEventFilter(eventType, fxHandler))
  }

  /** Calls `handler` whenever the node gains (`true`) or loses (`false`) the keyboard focus. */
  def onFocusChange[C <: AbstractComponent](handler: Boolean => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription = {
    val comp = ev(scope)
    comp.ownFx(comp.node.focusedProperty().subscribe { (_: java.lang.Boolean, focused: java.lang.Boolean) =>
      if (!comp.isDisposed) comp.environment.dispatch(handler(focused.booleanValue))
    })
  }

  def onAction[C <: AbstractComponent](handler: ActionEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    on(ActionEvent.ACTION)(handler)

  def onClick[C <: AbstractComponent](handler: MouseEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    on(MouseEvent.MOUSE_CLICKED)(handler)

  def onDoubleClick[C <: AbstractComponent](handler: MouseEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    on(MouseEvent.MOUSE_CLICKED) { event =>
      if (event.getButton == MouseButton.PRIMARY && event.getClickCount == 2) {
        handler(event)
      }
    }

  def onMousePressed[C <: AbstractComponent](handler: MouseEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    on(MouseEvent.MOUSE_PRESSED)(handler)

  def onMouseReleased[C <: AbstractComponent](handler: MouseEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    on(MouseEvent.MOUSE_RELEASED)(handler)

  def onMouseEntered[C <: AbstractComponent](handler: MouseEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    on(MouseEvent.MOUSE_ENTERED)(handler)

  def onMouseExited[C <: AbstractComponent](handler: MouseEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    on(MouseEvent.MOUSE_EXITED)(handler)

  def onMouseMoved[C <: AbstractComponent](handler: MouseEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    on(MouseEvent.MOUSE_MOVED)(handler)

  def onMouseDragged[C <: AbstractComponent](handler: MouseEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    on(MouseEvent.MOUSE_DRAGGED)(handler)

  def onKeyPressed[C <: AbstractComponent](handler: KeyEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    on(KeyEvent.KEY_PRESSED)(handler)

  def onKeyReleased[C <: AbstractComponent](handler: KeyEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    on(KeyEvent.KEY_RELEASED)(handler)

  def onKeyTyped[C <: AbstractComponent](handler: KeyEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    on(KeyEvent.KEY_TYPED)(handler)

  /** Attaches a `KEY_PRESSED` handler to whichever `Scene` currently hosts `scope.node`,
    * rebinding automatically on scene changes and detaching on unmount.
    */
  def onSceneKeyPressed[C <: AbstractComponent](handler: KeyEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription = {
    val comp                         = ev(scope)
    val n                            = comp.node
    val fxHandler: EventHandler[KeyEvent] = event => comp.environment.dispatch(handler(event))
    var attachedScene: Scene | Null  = null

    def detachCurrent(): Unit =
      if (attachedScene != null) {
        attachedScene.removeEventHandler(KeyEvent.KEY_PRESSED, fxHandler)
        attachedScene = null
      }

    val sceneSub = n.sceneProperty().subscribe { nextScene =>
      detachCurrent()
      if (!comp.isDisposed && nextScene != null) {
        nextScene.addEventHandler(KeyEvent.KEY_PRESSED, fxHandler)
        attachedScene = nextScene
      }
    }

    comp.ownFx { () =>
      sceneSub.unsubscribe()
      detachCurrent()
    }
  }

  /** Attaches a `KeyEvent` filter (`addEventFilter`, capture phase) to whichever `Scene` currently
    * hosts `scope.node`, rebinding on scene changes and detaching on unmount.
    */
  def onSceneKeyEventFilter[C <: AbstractComponent](
      eventType: EventType[KeyEvent] = KeyEvent.ANY
  )(handler: KeyEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription = {
    val comp                              = ev(scope)
    val n                                 = comp.node
    val fxHandler: EventHandler[KeyEvent] = event => comp.environment.dispatch(handler(event))
    var attachedScene: Scene | Null       = null

    def detachCurrent(): Unit =
      if (attachedScene != null) {
        attachedScene.removeEventFilter(eventType, fxHandler)
        attachedScene = null
      }

    val sceneSub = n.sceneProperty().subscribe { nextScene =>
      detachCurrent()
      if (!comp.isDisposed && nextScene != null) {
        nextScene.addEventFilter(eventType, fxHandler)
        attachedScene = nextScene
      }
    }

    comp.ownFx { () =>
      sceneSub.unsubscribe()
      detachCurrent()
    }
  }

  /** Convenience for a scene-level `KEY_PRESSED` capture filter. */
  def onSceneKeyFilter[C <: AbstractComponent](handler: KeyEvent => Unit)(using
      scope: C
  )(using ev: C <:< NodeComponent[?]): Subscription =
    onSceneKeyEventFilter(KeyEvent.KEY_PRESSED)(handler)

  /** Live observable [[KeyModifiers]] state of the window hosting `scope.node`. Updates during
    * capture phase on key press/release, before any scene filter, and resets to
    * [[KeyModifiers.None]] whenever the hosting window loses or regains focus or detaches.
    */
  def sceneModifiers[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< NodeComponent[?]): ObservableValue[KeyModifiers] = {
    val comp  = ev(scope)
    val n     = comp.node
    val state = new SimpleObjectProperty[KeyModifiers](KeyModifiers.None)

    val keyFilter: EventHandler[KeyEvent] = event => {
      if (event.getEventType != KeyEvent.KEY_TYPED) {
        val next = KeyModifiers.fromEvent(event)
        if (state.getValue != next) state.setValue(next)
      }
    }

    var windowSub: Subscription       = Subscription.EMPTY
    var focusSub: Subscription        = Subscription.EMPTY

    def detachWindowFocus(): Unit = {
      focusSub.unsubscribe()
      focusSub = Subscription.EMPTY
    }

    def attachWindow(win: Window | Null): Unit = {
      detachWindowFocus()
      if (win != null && !comp.isDisposed) {
        // On the window, ahead of every scene filter: a scene filter that opens a modal dialog for
        // this very key would otherwise let the key reach this filter only after the dialog closed,
        // latching modifiers that were released long ago.
        win.addEventFilter(KeyEvent.ANY, keyFilter)
        val filterSub: Subscription = () => win.removeEventFilter(KeyEvent.ANY, keyFilter)
        if (!win.isFocused && state.getValue != KeyModifiers.None) {
          state.setValue(KeyModifiers.None)
        }
        // Modifiers pressed or released while another window had focus are unknown (e.g. the
        // release of the key that opened a modal dialog may still arrive here after focus moved),
        // so both losing and regaining focus start over from None until the next key event.
        val focusedSub = win.focusedProperty().subscribe { (_: java.lang.Boolean) =>
          if (state.getValue != KeyModifiers.None) {
            state.setValue(KeyModifiers.None)
          }
        }
        focusSub = filterSub.and(focusedSub)
      } else if (state.getValue != KeyModifiers.None) {
        state.setValue(KeyModifiers.None)
      }
    }

    def detachScene(): Unit = {
      detachWindowFocus()
      windowSub.unsubscribe()
      windowSub = Subscription.EMPTY
      if (state.getValue != KeyModifiers.None) {
        state.setValue(KeyModifiers.None)
      }
    }

    val sceneSub = n.sceneProperty().subscribe { nextScene =>
      detachScene()
      if (!comp.isDisposed && nextScene != null) {
        windowSub = nextScene.windowProperty().subscribe(w => attachWindow(w))
      }
    }

    comp.ownFx { () =>
      sceneSub.unsubscribe()
      detachScene()
    }
    state
  }
}
