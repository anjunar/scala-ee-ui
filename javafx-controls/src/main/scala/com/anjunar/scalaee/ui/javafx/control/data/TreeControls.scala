package com.anjunar.scalaee.ui.javafx.control.data

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.control.{ControlComponent, HasGraphicSlot, NativeComponent, NativeHostNode, NativeListHost}
import com.anjunar.scalaee.ui.javafx.component.FxSlotComponent
import com.anjunar.scalaee.ui.javafx.fx.FxThreadGuard
import java.util.Comparator
import javafx.beans.property.Property
import javafx.beans.value.ObservableValue
import javafx.collections.ObservableList
import javafx.scene.{Node, control as jfxc}
import javafx.util.Subscription
import scala.reflect.{ClassTag, classTag}

trait HasTreeRoot[A] {
  private[ui] def rootProperty: Property[jfxc.TreeItem[A]]
}

object TreeItem {
  def treeItem[A](value: A)(body: TreeItem[A] ?=> Unit = (_: TreeItem[A]) ?=> ())(using
      AbstractComponent
  ): TreeItem[A] = DslLayer.child(new TreeItem(value))(body)

  def treeRoot[C <: AbstractComponent, A](body: AbstractComponent ?=> Unit)(using
      scope: C
  )(using
      ev: C <:< HasTreeRoot[A]
  ): FxSlotComponent[jfxc.TreeItem[A]] = {
    val property = ev(scope).rootProperty
    val slot     = new FxSlotComponent[jfxc.TreeItem[A]](
      "Tree.root",
      () => property.getValue,
      node => {
        property.getBean match {
          case owner: Node => FxThreadGuard.checkNodeMutation(owner, "Tree.root")
          case _           => ()
        }
        property.setValue(node)
      },
      {
        case host: NativeHostNode[?] =>
          host.underlying match {
            case item: jfxc.TreeItem[?] => item.asInstanceOf[jfxc.TreeItem[A]]
            case _                      =>
              throw new IllegalArgumentException("Tree.root accepts only treeItem children.")
          }
        case _ => throw new IllegalArgumentException("Tree.root accepts only treeItem children.")
      }
    )
    DslLayer.child(slot)(body)
  }
}

class TreeItem[A](value: A)
    extends NativeComponent[jfxc.TreeItem[A]]
    with NativeListHost[jfxc.TreeItem[A]]
    with HasGraphicSlot {
  override protected def createNative(): jfxc.TreeItem[A]      = new jfxc.TreeItem(value)
  override protected def childType: ClassTag[jfxc.TreeItem[A]] = classTag[jfxc.TreeItem[A]]
  override protected def nativeChildren: ObservableList[jfxc.TreeItem[A]] = native.getChildren
  override private[ui] def graphicProperty: Property[Node]               = native.graphicProperty()
}

class TreeView[A](root: jfxc.TreeItem[A] | Null = null)
    extends ControlComponent[jfxc.TreeView[A]]
    with HasSelection[jfxc.TreeItem[A]]
    with HasTreeRoot[A] {
  override protected def createNode(): jfxc.TreeView[A] = new jfxc.TreeView(root)
  override private[ui] def selection: jfxc.MultipleSelectionModel[jfxc.TreeItem[A]] =
    node.getSelectionModel
  override private[ui] def rootProperty: Property[jfxc.TreeItem[A]] = node.rootProperty()

  def renderCells(
      render: A => AbstractComponent ?=> Unit
  ): Unit =
    install(CellRenderer.Declarative(render))

  def bindCells(
      render: ObservableValue[A] => AbstractComponent ?=> Unit
  ): Unit =
    install(CellRenderer.Bound(render))

  private var retireFactory = Subscription.EMPTY

  private def install(renderer: CellRenderer[A]): Unit = {
    val property = node.cellFactoryProperty()
    retireFactory.unsubscribe()
    retireFactory = CellMountHost.install(this, property) { factory =>
      new jfxc.TreeCell[A] {
        private val host = new CellMountHost(this, factory, renderer.toCore)
        override protected def updateItem(item: A, empty: Boolean): Unit = {
          super.updateItem(item, empty)
          host.update(item, empty)
        }
      }
    }
  }

  override protected def onDispose(): Unit = {
    retireFactory = Subscription.EMPTY
    super.onDispose()
  }

}

/** Model side of a lazily loaded tree (§ TreeView with reloading): leaf test, asynchronous children
  * and expansion events. `deliver` must be called on the FX thread.
  */
trait LazyTreeSource[A] {
  def isLeaf(value: A): Boolean
  def children(value: A, deliver: Seq[A] => Unit): Unit
  def onExpansion(value: A, expanded: Boolean): Unit = ()
}

/** Tree item whose children are requested on first expansion; existing child items (and so their
  * expansion state) survive a reload when their values are equal.
  */
final class LazyTreeItem[A] private[data] (value: A, source: LazyTreeSource[A]) extends jfxc.TreeItem[A](value) {
  private var requested = false
  private var loaded    = false
  private var leaf      = source.isLeaf(value)
  private var waiting   = Vector.empty[() => Unit]

  expandedProperty().subscribe { (_: java.lang.Boolean, expanded: java.lang.Boolean) =>
    if (expanded) ensureLoaded()
    source.onExpansion(getValue, expanded)
  }

  override def isLeaf: Boolean = leaf

  def isLoaded: Boolean = loaded

  def ensureLoaded(): Unit =
    if (!requested && !leaf) {
      requested = true
      source.children(getValue, setChildValues)
    }

  /** Requests the children again (after a change on disk). */
  def reload(): Unit =
    if (!leaf || !source.isLeaf(getValue)) {
      leaf = source.isLeaf(getValue)
      requested = false
      if (isExpanded || loaded) ensureLoaded()
    }

  private[data] def whenLoaded(action: () => Unit): Unit =
    if (loaded || leaf) action()
    else {
      waiting :+= action
      ensureLoaded()
    }

  private def setChildValues(values: Seq[A]): Unit = {
    FxThreadGuard.requireFxThread("LazyTreeItem.children")
    val existing = getChildren.toArray.toVector.collect { case child: LazyTreeItem[A] @unchecked => child }
    val next     = values.map(v => existing.find(_.getValue == v).getOrElse(new LazyTreeItem(v, source)))
    getChildren.setAll(next*)
    loaded = true
    val pending = waiting
    waiting = Vector.empty
    pending.foreach(_.apply())
  }
}

object TreeView {
  def treeView[A](root: jfxc.TreeItem[A] | Null = null)(
      body: TreeView[A] ?=> Unit = (_: TreeView[A]) ?=> ()
  )(using AbstractComponent): TreeView[A] = DslLayer.child(new TreeView[A](root))(body)

  /** Tree whose items load their children on expansion from `source`. */
  def lazyTreeView[A](root: A, source: LazyTreeSource[A], showRoot: Boolean = true)(
      body: TreeView[A] ?=> Unit = (_: TreeView[A]) ?=> ()
  )(using AbstractComponent): TreeView[A] = {
    val rootItem = new LazyTreeItem[A](root, source)
    DslLayer.child(new TreeView[A](rootItem)) { view ?=>
      view.node.setShowRoot(showRoot)
      rootItem.setExpanded(true)
      body(using view)
    }
  }

  /** Lightweight cells (text and optional graphic, no component per cell) for large trees. */
  def treeTextCells[A](text: A => String, graphic: A => Node | Null = (_: A) => null)(using view: TreeView[A]): Unit = {
    val tree = view.node
    FxThreadGuard.checkNodeMutation(tree, "TreeView.cellFactory")
    tree.setCellFactory { _ =>
      new jfxc.TreeCell[A] {
        override protected def updateItem(item: A, empty: Boolean): Unit = {
          super.updateItem(item, empty)
          if (empty || item == null) { setText(null); setGraphic(null) }
          else { setText(text(item)); setGraphic(graphic(item)) }
        }
      }
    }
  }

  /** The value under the tree's cursor. */
  def selectedValue[A](using view: TreeView[A]): ObservableValue[Option[A]] =
    view.node.getSelectionModel.selectedItemProperty().map[Option[A]](item => Option(item).map(_.getValue)).orElse(None)

  /** Expands the path from the root (the first element must equal the root's value), loading
    * children on the way, then selects and scrolls to the last element.
    */
  def revealPath[A](path: Seq[A])(using view: TreeView[A]): Unit = {
    val tree = view.node
    def step(item: jfxc.TreeItem[A], rest: Seq[A]): Unit =
      rest match {
        case Seq() =>
          if (!view.isDisposed) {
            tree.getSelectionModel.select(item)
            val row = tree.getRow(item)
            if (row >= 0) tree.scrollTo(math.max(0, row - 3))
          }
        case next +: tail =>
          def descend(): Unit =
            item.getChildren.toArray.toVector.collectFirst {
              case child: jfxc.TreeItem[A] @unchecked if child.getValue == next => child
            } match {
              case Some(child) =>
                if (tail.nonEmpty) child.setExpanded(true)
                step(child, tail)
              case None => step(item, Seq.empty)
            }
          item match {
            case lazyItem: LazyTreeItem[A] @unchecked =>
              item.setExpanded(true)
              lazyItem.whenLoaded(() => descend())
            case _ =>
              item.setExpanded(true)
              descend()
          }
      }
    Option(tree.getRoot).foreach { root =>
      path match {
        case head +: tail if root.getValue == head => step(root, tail)
        case _                                     => ()
      }
    }
  }

  /** Reloads the children of every loaded item whose value satisfies `matches`. */
  def reloadTreeItems[A](matches: A => Boolean)(using view: TreeView[A]): Unit = {
    def visit(item: jfxc.TreeItem[A]): Unit = {
      item match {
        case lazyItem: LazyTreeItem[A] @unchecked if lazyItem.isLoaded && matches(item.getValue) => lazyItem.reload()
        case _                                                                                  => ()
      }
      item.getChildren.toArray.toVector.foreach { case child: jfxc.TreeItem[A] @unchecked => visit(child) }
    }
    Option(view.node.getRoot).foreach(visit)
  }

  /** Replaces the root (e.g. after navigating to another drive). */
  def resetTreeRoot[A](root: A, source: LazyTreeSource[A])(using view: TreeView[A]): Unit = {
    val item = new LazyTreeItem[A](root, source)
    view.node.setRoot(item)
    item.setExpanded(true)
  }

  def treeRootValue[A](using view: TreeView[A]): Option[A] = Option(view.node.getRoot).map(_.getValue)
}

class TreeTableView[A](root: jfxc.TreeItem[A] | Null = null)
    extends ControlComponent[jfxc.TreeTableView[A]]
    with HasSelection[jfxc.TreeItem[A]]
    with HasTreeRoot[A]
    with NativeListHost[jfxc.TreeTableColumn[A, ?]] {
  override protected def createNode(): jfxc.TreeTableView[A] = new jfxc.TreeTableView(root)
  override private[ui] def selection: jfxc.MultipleSelectionModel[jfxc.TreeItem[A]] =
    node.getSelectionModel
  override private[ui] def rootProperty: Property[jfxc.TreeItem[A]]     = node.rootProperty()
  override protected def childType: ClassTag[jfxc.TreeTableColumn[A, ?]] =
    classTag[jfxc.TreeTableColumn[A, ?]]
  override protected def nativeChildren: ObservableList[jfxc.TreeTableColumn[A, ?]] = {
    val table = node
    FxThreadGuard.checkNodeMutation(table, "TreeTableView.columns")
    table.getColumns
  }
}

object TreeTableView {
  def treeTableView[A](root: jfxc.TreeItem[A] | Null = null)(
      body: TreeTableView[A] ?=> Unit = (_: TreeTableView[A]) ?=> ()
  )(using AbstractComponent): TreeTableView[A] = DslLayer.child(new TreeTableView[A](root))(body)

  def treeTableColumn[T, A](title: T)(using
      owner: TreeTableView[A]
  )(
      render: A => AbstractComponent ?=> Unit
  )(using
      scope: AbstractComponent,
      tv: FxTextValue[T]
  ): TreeTableColumn[A] =
    mountColumn(title, owner, CellRenderer.Declarative(render), None)

  def treeTableColumn[T, A, K](title: T, sortBy: A => K)(using
      owner: TreeTableView[A]
  )(
      render: A => AbstractComponent ?=> Unit
  )(using
      scope: AbstractComponent,
      tv: FxTextValue[T],
      ordering: Ordering[K]
  ): TreeTableColumn[A] =
    mountColumn(title, owner, CellRenderer.Declarative(render), Some(Ordering.by(sortBy)))

  def treeTableColumnBound[T, A](title: T)(using
      owner: TreeTableView[A]
  )(
      render: ObservableValue[A] => AbstractComponent ?=> Unit
  )(using
      scope: AbstractComponent,
      tv: FxTextValue[T]
  ): TreeTableColumn[A] =
    mountColumn(title, owner, CellRenderer.Bound(render), None)

  def treeTableColumnBound[T, A, K](title: T, sortBy: A => K)(using
      owner: TreeTableView[A]
  )(
      render: ObservableValue[A] => AbstractComponent ?=> Unit
  )(using
      scope: AbstractComponent,
      tv: FxTextValue[T],
      ordering: Ordering[K]
  ): TreeTableColumn[A] =
    mountColumn(title, owner, CellRenderer.Bound(render), Some(Ordering.by(sortBy)))

  private def mountColumn[A, T](
      title: T,
      owner: TreeTableView[A],
      renderer: CellRenderer[A],
      ordering: Option[Comparator[A]]
  )(using
      scope: AbstractComponent,
      tv: FxTextValue[T]
  ): TreeTableColumn[A] = {
    DslLayer.innermostSlotOwner(owner, scope, "treeTableColumn")
    DslLayer.child(new TreeTableColumn(owner, renderer, ordering)) { column ?=>
      FxTextValue.applyTo(title)(column.native.setText)
    }
  }
}

class TreeTableColumn[A] private[data] (
    owner: TreeTableView[A],
    renderer: CellRenderer[A],
    ordering: Option[Comparator[A]]
)
    extends NativeComponent[jfxc.TreeTableColumn[A, A]] {
  override protected def createNative(): jfxc.TreeTableColumn[A, A] = {
    val column = new jfxc.TreeTableColumn[A, A]()
    column.setSortable(ordering.isDefined)
    ordering.foreach(column.setComparator)
    column.setCellValueFactory(features => features.getValue.valueProperty())
    column.setCellFactory { _ =>
      new jfxc.TreeTableCell[A, A] {
        private val host = new CellMountHost(this, owner, renderer.toCore)
        override protected def updateItem(item: A, empty: Boolean): Unit = {
          super.updateItem(item, empty)
          host.update(item, empty)
        }
      }
    }
    column
  }
}
