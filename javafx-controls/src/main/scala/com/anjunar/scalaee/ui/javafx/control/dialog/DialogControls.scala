package com.anjunar.scalaee.ui.javafx.control.dialog

import com.anjunar.scalaee.ui.javafx.component.FxChildHost
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.control.{HasContentSlot, HasGraphicSlot, NativeComponent}
import com.anjunar.scalaee.ui.javafx.component.{RegionComponent, FxSlotComponent}
import com.anjunar.scalaee.ui.javafx.fx.FxThreadGuard
import com.anjunar.scalaee.ui.javafx.stage.{SceneComponent, WindowHeaderBar, WindowHeaderLayout}
import javafx.beans.binding.Bindings
import javafx.beans.property.Property
import javafx.event.EventHandler
import javafx.geometry.Pos
import javafx.scene.{Node, control as jfxc}
import javafx.stage.Modality
import javafx.util.Subscription

class DialogPane private[dialog] (existing: jfxc.DialogPane)
    extends RegionComponent[jfxc.DialogPane]
    with FxChildHost
    with HasContentSlot
    with HasGraphicSlot {
  override protected def createNode(): jfxc.DialogPane      = existing
  override private[ui] def contentProperty: Property[Node] = node.contentProperty()
  override private[ui] def graphicProperty: Property[Node] = node.graphicProperty()

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    throw new IllegalArgumentException(
      "DialogPane requires an explicit header, content or graphic slot."
    )
  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = ()
  override private[ui] def detachChild(child: HostNode): Unit                         = ()
}

object DialogPane {
  def dialogPane(
      body: DialogPane ?=> Unit
  )(using scope: AbstractComponent, owner: DialogComponent[?, ?]): Unit =
    DslLayer.renderInto(DslLayer.innermostSlotOwner(owner, scope, "dialogPane").pane)(body)

  def header(
      body: AbstractComponent ?=> Unit
  )(using scope: AbstractComponent, owner: DialogPane): FxSlotComponent[Node] = {
    val pane = DslLayer.innermostSlotOwner(owner, scope, "DialogPane.header")
    DslLayer.child(FxSlotComponent.propertySlot("DialogPane.header", pane.node.headerProperty()))(
      body
    )(using scope)
  }

  def buttonTypes[C <: AbstractComponent](types: jfxc.ButtonType*)(using
      scope: C
  )(using
      ev: C <:< DialogPane
  ): Unit = ev(scope).node.getButtonTypes.setAll(types*)
}

/** Replaces the native title bar of a JavaFX dialog with a [[WindowHeaderBar]] carrying the dialog
  * title (§3.8). Must run before the dialog is shown; modal dialogs keep only the platform's close
  * button.
  */
object DialogHeader {
  def install(
      dialog: jfxc.Dialog[?],
      layout: WindowHeaderLayout = WindowHeaderLayout.current
  ): WindowHeaderBar = {
    val header = new WindowHeaderBar(layout)
    header.getStyleClass.add("dialog-header")
    val title = new jfxc.Label()
    title.getStyleClass.add("window-title")
    title.textProperty().bind(dialog.titleProperty())
    WindowHeaderBar.draggable(title)
    val section = if (layout.centerAlignment == Pos.CENTER) header.center else header.start
    section.getChildren.add(title)
    dialog.initStyle(WindowHeaderBar.stageStyle)
    dialog.getDialogPane.setHeader(header)
    header
  }
}

abstract class DialogComponent[R, D <: jfxc.Dialog[R]] extends NativeComponent[D] {
  private var paneRef: Option[DialogPane] = None

  final def pane: DialogPane = {
    checkAlive("dialogPane")
    paneRef.getOrElse(throw new IllegalStateException("Dialog pane is not mounted."))
  }

  private[dialog] final def dialogHandle: jfxc.Dialog[R] = native

  final def result: Option[R] = Option(native.getResult)

  final def onResult(handler: Option[R] => Unit): Subscription = {
    val dialog                                   = native
    val listener: EventHandler[jfxc.DialogEvent] = _ => environment.dispatch(handler(Option(dialog.getResult)))
    dialog.addEventHandler(jfxc.DialogEvent.DIALOG_HIDDEN, listener)
    this.ownFx(() => dialog.removeEventHandler(jfxc.DialogEvent.DIALOG_HIDDEN, listener))
  }

  private[dialog] def installPane(modality: Modality, inheritStylesheets: Boolean): Unit = {
    val dialog = native
    val scene  = SceneComponent.enclosing(this)
    scene.flatMap(sc => Option(sc.scene.getWindow)).foreach(dialog.initOwner)
    dialog.initModality(modality)

    val node    = dialog.getDialogPane
    val mounted = Runtime.mountDetached(new DialogPane(node), this)
    paneRef = Some(mounted)

    // Owner teardown closes the window even if the dialog's close-request handler vetoes dismissal.
    this.ownFx(() =>
      Option(node.getScene).flatMap(sc => Option(sc.getWindow)).foreach(_.hide())
    )
    if (inheritStylesheets) {
      scene.foreach { sc =>
        val target = node.getStylesheets
        val source = sc.stylesheetsProperty
        Bindings.bindContent(target, source)
        this.ownFx(() => Bindings.unbindContent(target, source))
      }
    }
  }

  private[dialog] def disposeWhenHidden(): Unit = {
    val dialog                                 = native
    val hidden: EventHandler[jfxc.DialogEvent] = _ =>
      if (isBound && !isDisposed) Runtime.unmount(this)
    dialog.addEventHandler(jfxc.DialogEvent.DIALOG_HIDDEN, hidden)
    this.ownFx(() => dialog.removeEventHandler(jfxc.DialogEvent.DIALOG_HIDDEN, hidden))
  }

  override protected def onDispose(): Unit = {
    paneRef = None
    super.onDispose()
  }
}

class Dialog[R] extends DialogComponent[R, jfxc.Dialog[R]] {
  override protected def createNative(): jfxc.Dialog[R] = new jfxc.Dialog[R]()
}

object Dialog {
  def dialog[R, T](
      title: T,
      modality: Modality = Modality.WINDOW_MODAL,
      show: Boolean = true,
      inheritStylesheets: Boolean = true
  )(body: Dialog[R] ?=> Unit)(using
      owner: AbstractComponent,
      tv: FxTextValue[T]
  ): Dialog[R] = open(new Dialog[R], title, modality, show, inheritStylesheets)(body)

  private[dialog] def open[R, A <: DialogComponent[R, ?], T](
      component: A,
      title: T,
      modality: Modality,
      show: Boolean,
      inheritStylesheets: Boolean
  )(body: A ?=> Unit)(using owner: AbstractComponent, tv: FxTextValue[T]): A = {
    FxThreadGuard.requireFxThread("Dialog")
    DslLayer.detached(component, owner) { mounted ?=>
      val dialog = mounted.dialogHandle
      mounted.installPane(modality, inheritStylesheets)
      FxTextValue.applyTo(title)(dialog.setTitle)
      body(using mounted)
      mounted.disposeWhenHidden()
      if (show) dialog.show()
    }
  }
}

class Alert(kind: jfxc.Alert.AlertType) extends DialogComponent[jfxc.ButtonType, jfxc.Alert] {
  override protected def createNative(): jfxc.Alert = new jfxc.Alert(kind)
}

object Alert {
  def alert[T](kind: jfxc.Alert.AlertType, title: T, show: Boolean = true)(
      body: Alert ?=> Unit = ()
  )(using AbstractComponent, FxTextValue[T]): Alert =
    Dialog.open(new Alert(kind), title, Modality.WINDOW_MODAL, show, inheritStylesheets = true)(
      body
    )
}

class ChoiceDialog[A](initial: A, choices: Seq[A])
    extends DialogComponent[A, jfxc.ChoiceDialog[A]] {
  override protected def createNative(): jfxc.ChoiceDialog[A] =
    new jfxc.ChoiceDialog[A](initial, choices*)
}

object ChoiceDialog {
  def choiceDialog[A, T](title: T, initial: A, choices: Seq[A], show: Boolean = true)(
      body: ChoiceDialog[A] ?=> Unit = (_: ChoiceDialog[A]) ?=> ()
  )(using AbstractComponent, FxTextValue[T]): ChoiceDialog[A] =
    Dialog.open(
      new ChoiceDialog(initial, choices),
      title,
      Modality.WINDOW_MODAL,
      show,
      inheritStylesheets = true
    )(body)
}

class TextInputDialog(initial: String) extends DialogComponent[String, jfxc.TextInputDialog] {
  override protected def createNative(): jfxc.TextInputDialog = new jfxc.TextInputDialog(initial)
}

object TextInputDialog {
  def textInputDialog[T](title: T, initial: String = "", show: Boolean = true)(
      body: TextInputDialog ?=> Unit = ()
  )(using AbstractComponent, FxTextValue[T]): TextInputDialog =
    Dialog.open(
      new TextInputDialog(initial),
      title,
      Modality.WINDOW_MODAL,
      show,
      inheritStylesheets = true
    )(body)
}
