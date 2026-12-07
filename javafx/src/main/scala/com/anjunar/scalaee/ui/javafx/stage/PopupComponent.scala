package com.anjunar.scalaee.ui.javafx.stage

import com.anjunar.scalaee.ui.javafx.component.FxChildHost
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, Runtime}
import com.anjunar.scalaee.ui.javafx.component.ObservableListChildHost
import com.anjunar.scalaee.ui.javafx.fx.FxThreadGuard
import javafx.stage.{Popup as JfxPopup}

final class PopupHostNode(val popup: JfxPopup) extends HostNode {
  override def underlying: JfxPopup = popup
}

/** Lifecycle wrapper around `javafx.stage.Popup`. Mounted as a Detached Child (§3.2) so its
  * content does not enter the owner's `ChildHost`, while still unmounting automatically when the
  * owner component unmounts.
  */
class PopupComponent extends AbstractComponent with FxChildHost {

  private var popupRef: JfxPopup | Null = null

  final def popup: JfxPopup = {
    checkAlive("popup")
    Option(popupRef).getOrElse(
      throw new IllegalStateException("PopupComponent has not been mounted yet.")
    )
  }

  override final def isVirtual: Boolean = false

  override private[ui] final def createHostNode(): HostNode = {
    FxThreadGuard.requireFxThread("Popup creation")
    val created = new JfxPopup()
    created.setAutoHide(true)
    popupRef = created
    new PopupHostNode(created)
  }

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.attach(null, popup.getContent, child, before, "PopupComponent")

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.move(null, popup.getContent, child, before, "PopupComponent")

  override private[ui] def detachChild(child: HostNode): Unit =
    ObservableListChildHost.detach(null, popup.getContent, child, "PopupComponent")

  override protected def onDispose(): Unit = {
    super.onDispose()
    val current = popupRef
    popupRef = null
    if (current != null) {
      if (current.isShowing) current.hide()
      current.getContent.clear()
    }
  }
}

object PopupComponent {
  def popup(body: PopupComponent ?=> Unit)(using owner: AbstractComponent): PopupComponent = {
    val mounted = Runtime.mountDetached(new PopupComponent(), owner)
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

  def autoHide[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< PopupComponent): Boolean =
    ev(scope).popup.isAutoHide

  def autoHide_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< PopupComponent): Unit =
    ev(scope).popup.setAutoHide(value)
}
