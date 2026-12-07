package com.anjunar.scalaee.ui.javafx.control.data

import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, CellMount, HostNode, Runtime}
import com.anjunar.scalaee.ui.component.CellRenderer as CoreRenderer
import com.anjunar.scalaee.property.javafx.asObservable
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.component.JfxHostNode
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope.componentScope
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import javafx.beans.property.ObjectProperty
import javafx.beans.value.ObservableValue
import javafx.scene.{Node, Scene}
import javafx.scene.control.Cell
import javafx.util.{Callback, Subscription}

/** scala-jfx's cell content: built per item, or once per cell from a JavaFX observable of the cell's item. */
private[data] enum CellRenderer[A] {
  case Declarative(render: A => AbstractComponent ?=> Unit)
  case Bound(render: ObservableValue[A] => AbstractComponent ?=> Unit)

  /** The core's renderer (6.8): a bound cell's holder reaches the block as an observable that its content owns. */
  def toCore: CoreRenderer[A] = this match {
    case Declarative(render) => CoreRenderer.Declarative(render)
    case Bound(render)       =>
      CoreRenderer.Bound(item => (content: AbstractComponent) ?=> render(item.asObservable(using componentScope(using content)))(using content))
  }
}

/** A JavaFX cell's content on the core's `CellMount` (6.8): the cell calls `update` from `updateItem`; when the cell
  * leaves its scene, its content is released on the next turn of the FX thread, unless it came back; when it comes
  * back with an item, the content is built again. scala-jfx's `CellMountHost`, whose cell-independent part is the
  * core's now.
  */
private[data] final class CellMountHost[A](
    cell: Cell[?],
    owner: AbstractComponent,
    renderer: CoreRenderer[A]
) {

  private val environment   = owner.environment
  private val content       = new CellMount[A](owner, renderer, showGraphic)
  private var item: A | Null = null
  private var empty          = true
  private var cleanupQueued  = false

  cell.sceneProperty().subscribe { (previous: Scene, current: Scene) =>
    if (previous != null && current == null) scheduleCleanup()
    else if (current != null && !empty && !content.isMounted) content.show(item.asInstanceOf[A])
  }

  def update(next: A, isEmpty: Boolean): Unit = {
    empty = isEmpty
    item = if (isEmpty) null else next
    cell.setText(null)
    if (isEmpty || owner.isDisposed || !owner.isBound) content.clear()
    else content.show(next)
    if (cell.getScene == null && content.isMounted) scheduleCleanup()
  }

  private def showGraphic(node: HostNode | Null): Unit =
    cell.setGraphic(node match {
      case jfx: JfxHostNode[?] => jfx.node
      case _                   => null
    })

  private def scheduleCleanup(): Unit =
    if (!cleanupQueued) {
      cleanupQueued = true
      environment.dispatcher.execute { () =>
        environment.run("Cell cleanup") {
          cleanupQueued = false
          if (cell.getScene == null) content.release()
        }
      }
    }
}

private[data] object CellMountHost {
  def install[V, C <: Cell[?]](
      owner: AbstractComponent,
      property: ObjectProperty[Callback[V, C]]
  )(create: AbstractComponent => C): Subscription = {
    val factory = new AbstractCustomComponent {}
    DslLayer.detached(factory, owner) { mounted ?=>
      val previous                  = property.getValue
      val installed: Callback[V, C] = _ => create(mounted)
      mounted.ownFx { () =>
        if (property.getValue eq installed) property.setValue(previous)
      }
      property.setValue(installed)
    }
    () => Runtime.unmount(factory)
  }
}
