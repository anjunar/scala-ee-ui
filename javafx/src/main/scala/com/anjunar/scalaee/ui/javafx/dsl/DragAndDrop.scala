package com.anjunar.scalaee.ui.javafx.dsl

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.javafx.component.NodeComponent
import com.anjunar.scalaee.ui.javafx.dsl.EventDsl.on
import javafx.scene.input.{ClipboardContent, DragEvent, MouseButton, MouseEvent, TransferMode}
import javafx.util.Subscription

object DragAndDrop {
  /** Exports the content of a primary-button drag through the native dragboard. */
  def dragSource[C <: AbstractComponent](modes: TransferMode*)(
      content: MouseEvent => Option[ClipboardContent]
  )(using scope: C)(using ev: C <:< NodeComponent[?]): Subscription = {
    val node = ev(scope).node
    on(MouseEvent.DRAG_DETECTED) { event =>
      if (event.getButton == MouseButton.PRIMARY) {
        content(event).filterNot(_.isEmpty).foreach { payload =>
          if (node.startDragAndDrop(modes*).setContent(payload)) event.consume()
        }
      }
    }
  }

  /** Negotiates the modes for each position independently. An accepted drop reports its result
    * to the gesture source, while events outside the accepted modes can bubble to a parent.
    */
  def dropTarget[C <: AbstractComponent](accept: DragEvent => Seq[TransferMode])(
      drop: DragEvent => Boolean
  )(using scope: C)(using ev: C <:< NodeComponent[?]): Subscription = {
    val over = on(DragEvent.DRAG_OVER) { event =>
      val modes = accept(event)
      if (modes.nonEmpty) {
        event.acceptTransferModes(modes*)
        event.consume()
      }
    }
    val dropped = on(DragEvent.DRAG_DROPPED) { event =>
      if (accept(event).contains(event.getTransferMode)) {
        try event.setDropCompleted(drop(event))
        finally event.consume()
      }
    }
    Subscription.combine(over, dropped)
  }
}
