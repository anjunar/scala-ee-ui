package com.anjunar.scalaee.ui.javafx.stage

import com.anjunar.scalaee.ui.javafx.component.FxChildHost
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, Runtime}
import com.anjunar.scalaee.ui.javafx.component.{NodeComponent, ObservableListChildHost}
import com.anjunar.scalaee.ui.javafx.fx.FxThreadGuard
import javafx.application.Platform
import javafx.css.PseudoClass
import javafx.event.EventHandler
import javafx.geometry.Insets
import javafx.scene.Node
import javafx.scene.layout as jfxl
import javafx.stage.{Popup as JfxPopup, PopupWindow, WindowEvent}

/** Where a [[PopoverWindow]] opens relative to its anchor node. */
enum PopoverPlacement {

  /** Below the anchor, left edges aligned (drop-down menus, pickers). */
  case BelowStart

  /** Below the anchor, right edges aligned. */
  case BelowEnd

  /** Above the anchor, left edges aligned. */
  case AboveStart

  /** Above the anchor, right edges aligned. */
  case AboveEnd
}

/** Auto-hiding popup anchored to a node (§3.8). Its content sits in [[surface]] (style class
  * `popover`), it takes over the stylesheets of the anchor's scene, and the anchor carries the
  * `:showing` pseudo-class while the popover is open. Escape and clicks outside close it.
  */
final class PopoverWindow(
    val placement: PopoverPlacement = PopoverPlacement.BelowStart,
    val gap: Double = 2.0
) extends JfxPopup {

  /** Styled container holding the popover content. */
  val surface: jfxl.StackPane = new jfxl.StackPane()
  surface.getStyleClass.add("popover")

  private var anchorNode: Node | Null = null

  setAutoHide(true)
  setHideOnEscape(true)
  setAnchorLocation(PopupWindow.AnchorLocation.CONTENT_TOP_LEFT)
  getContent.add(surface)
  // The popup's root becomes `.root` of the copied stylesheets; only the surface may paint.
  getScene.getRoot.setStyle("-fx-background-color: transparent;")

  addEventHandler(
    WindowEvent.WINDOW_HIDDEN,
    (_: WindowEvent) => {
      val anchor = anchorNode
      anchorNode = null
      if (anchor != null) anchor.pseudoClassStateChanged(PopoverWindow.Showing, false)
    }
  )

  /** Opens the popover at `anchor`, or closes it when it is already open there. */
  def toggle(anchor: Node): Unit =
    if (isShowing && (anchorNode eq anchor)) hide() else showAt(anchor)

  /** Opens the popover next to `anchor` according to [[placement]]. */
  def showAt(anchor: Node): Unit = {
    FxThreadGuard.requireFxThread("PopoverWindow.showAt")
    val ownerScene = anchor.getScene
    require(ownerScene != null && ownerScene.getWindow != null, "Popover anchor is not showing in a window.")
    if (isShowing) hide()

    getScene.getStylesheets.setAll(ownerScene.getStylesheets)
    surface.applyCss()
    surface.autosize()

    val bounds = anchor.localToScreen(anchor.getBoundsInLocal)
    val width  = surface.prefWidth(-1)
    val height = surface.prefHeight(width)
    val x = placement match {
      case PopoverPlacement.BelowStart | PopoverPlacement.AboveStart => bounds.getMinX
      case PopoverPlacement.BelowEnd | PopoverPlacement.AboveEnd     => bounds.getMaxX - width
    }
    val y = placement match {
      case PopoverPlacement.BelowStart | PopoverPlacement.BelowEnd => bounds.getMaxY + gap
      case PopoverPlacement.AboveStart | PopoverPlacement.AboveEnd => bounds.getMinY - gap - height
    }

    anchorNode = anchor
    anchor.pseudoClassStateChanged(PopoverWindow.Showing, true)
    show(anchor, x, y)
  }

  /** [[toggle]] at the node of a DSL component. */
  def toggle(anchor: NodeComponent[?]): Unit = toggle(anchor.node)

  /** [[showAt]] at the node of a DSL component. */
  def showAt(anchor: NodeComponent[?]): Unit = showAt(anchor.node)

  /** [[showAndWait]] at the node of a DSL component. */
  def showAndWait(anchor: NodeComponent[?]): Unit = showAndWait(anchor.node)

  /** Opens the popover and blocks in a nested event loop until it closes, like `Stage.showAndWait`. */
  def showAndWait(anchor: Node): Unit = {
    FxThreadGuard.requireFxThread("PopoverWindow.showAndWait")
    if (!Platform.canStartNestedEventLoop) {
      throw new IllegalStateException("showAndWait is not allowed during animation or layout processing.")
    }
    showAt(anchor)
    if (isShowing) {
      val loop                             = new Object
      val closed: EventHandler[WindowEvent] = _ => Platform.exitNestedEventLoop(loop, null)
      addEventHandler(WindowEvent.WINDOW_HIDDEN, closed)
      try Platform.enterNestedEventLoop(loop)
      finally removeEventHandler(WindowEvent.WINDOW_HIDDEN, closed)
    }
  }
}

object PopoverWindow {
  private val Showing: PseudoClass = PseudoClass.getPseudoClass("showing")
}

/** Lifecycle wrapper around [[PopoverWindow]]; mounted as a Detached Child of its owner so it closes
  * when the owner unmounts. Children mount into the popover's surface.
  */
class PopoverComponent(placement: PopoverPlacement, gap: Double) extends AbstractComponent with FxChildHost {

  private var popoverRef: PopoverWindow | Null = null

  final def popover: PopoverWindow = {
    checkAlive("popover")
    Option(popoverRef).getOrElse(
      throw new IllegalStateException("PopoverComponent has not been mounted yet.")
    )
  }

  override final def isVirtual: Boolean = false

  override private[ui] final def createHostNode(): HostNode = {
    FxThreadGuard.requireFxThread("Popover creation")
    val created = new PopoverWindow(placement, gap)
    popoverRef = created
    new PopupHostNode(created)
  }

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.attach(popover.surface, popover.surface.getChildren, child, before, "Popover")

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.move(popover.surface, popover.surface.getChildren, child, before, "Popover")

  override private[ui] def detachChild(child: HostNode): Unit =
    ObservableListChildHost.detach(popover.surface, popover.surface.getChildren, child, "Popover")

  override private[ui] def applyChildMargin(child: Node, margin: Option[Insets]): Unit =
    jfxl.StackPane.setMargin(child, margin.orNull)

  override protected def onDispose(): Unit = {
    super.onDispose()
    val current = popoverRef
    popoverRef = null
    if (current != null && current.isShowing) current.hide()
  }
}

object PopoverComponent {
  def popover(placement: PopoverPlacement = PopoverPlacement.BelowStart, gap: Double = 2.0)(
      body: PopoverComponent ?=> Unit
  )(using owner: AbstractComponent): PopoverComponent = {
    val mounted = Runtime.mountDetached(new PopoverComponent(placement, gap), owner)
    try {
      body(using mounted)
      mounted
    } catch {
      case error: Throwable =>
        try Runtime.unmount(mounted)
        catch {
          case cleanup: Throwable =>
            if (cleanup ne error) error.addSuppressed(cleanup)
        }
        throw error
    }
  }
}
