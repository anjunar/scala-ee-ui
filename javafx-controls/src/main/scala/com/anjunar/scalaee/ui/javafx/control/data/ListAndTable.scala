package com.anjunar.scalaee.ui.javafx.control.data

import com.anjunar.scalaee.property.javafx.asFxDoubleProperty
import com.anjunar.scalaee.property.{ReadOnlyProperty, ReadOnlyListProperty}
import com.anjunar.scalaee.property.javafx.{asObservable, asObservableList}
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.control.{ControlComponent, HasItems, NativeComponent, NativeListHost}
import com.anjunar.scalaee.ui.javafx.component.FxSlotComponent
import com.anjunar.scalaee.ui.javafx.dsl.HasOrientation
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxObservables, FxThreadGuard}
import java.util.Comparator
import javafx.beans.{Observable, property as jfxp}
import javafx.beans.property.ReadOnlyObjectWrapper
import javafx.beans.value.ObservableValue
import javafx.collections.{ListChangeListener, ObservableList}
import javafx.collections.transformation.SortedList
import javafx.css.PseudoClass
import javafx.geometry.{Orientation, Pos}
import javafx.scene.{Node, control as jfxc}
import javafx.scene.control.skin.VirtualFlow
import javafx.scene.input.MouseButton
import javafx.util.Subscription

import scala.collection.mutable
import scala.jdk.CollectionConverters.*
import scala.reflect.{ClassTag, classTag}

/** External column sort descriptor (`columnId` matches `TableColumn.getId`). */
final case class ColumnSort(columnId: String, descending: Boolean = false)

class ListView[A]
    extends ControlComponent[jfxc.ListView[A]]
    with HasItems[A]
    with HasSelection[A]
    with HasOrientation {
  override protected def createNode(): jfxc.ListView[A]                  = new jfxc.ListView[A]()
  override private[ui] def getItemsList: ObservableList[A]              = node.getItems
  override private[ui] def setItemsList(items: ObservableList[A]): Unit = {
    val list = node
    FxThreadGuard.checkNodeMutation(list, "ListView.items")
    itemsGuard.unsubscribe()
    itemsGuard = Subscription.EMPTY
    if (items == null) list.setItems(items)
    else {
      // JavaFX calls a list's listeners in the order they were added: one before setItems runs ahead of the selection
      // model's, one after runs behind it, so a binding sees the model only once it has followed a change (13.2).
      val before: ListChangeListener[A] = _ => itemsMutationDepth += 1
      val after: ListChangeListener[A]  = _ => {
        if (itemsMutationDepth > 0) itemsMutationDepth -= 1
        if (itemsMutationDepth == 0 && !isDisposed) afterItemsMutation.toVector.foreach(_.apply())
      }
      items.addListener(before)
      try list.setItems(items)
      catch {
        case error: Throwable =>
          items.removeListener(before)
          throw error
      }
      items.addListener(after)
      itemsGuard = () => {
        items.removeListener(before)
        items.removeListener(after)
        itemsMutationDepth = 0
      }
    }
  }

  private var itemsGuard: Subscription = Subscription.EMPTY
  private var itemsMutationDepth       = 0
  private val afterItemsMutation       = mutable.ArrayBuffer.empty[() => Unit]

  override private[ui] def isInItemsMutation: Boolean = itemsMutationDepth > 0

  override private[ui] def indexOfItem(item: A): Int = node.getItems.indexOf(item)

  override private[ui] def onAfterItemsMutation(cb: () => Unit): Subscription = {
    afterItemsMutation += cb
    () => afterItemsMutation -= cb
  }

  override private[ui] def selection: jfxc.MultipleSelectionModel[A]     = node.getSelectionModel
  override private[ui] def getOrientationValue: Orientation              = node.getOrientation
  override private[ui] def setOrientationValue(value: Orientation): Unit = {
    val list = node
    FxThreadGuard.checkNodeMutation(list, "ListView.orientation")
    list.setOrientation(value)
  }

  def renderCells(
      render: A => AbstractComponent ?=> Unit
  ): Unit =
    install(CellRenderer.Declarative(render).toCore)

  def bindCells(
      render: ObservableValue[A] => AbstractComponent ?=> Unit
  ): Unit =
    install(CellRenderer.Bound(render).toCore)

  /** The core's cell renderer (6.8): content built per item, or one block per cell over a holder of its item. */
  def cells(renderer: com.anjunar.scalaee.ui.component.CellRenderer[A]): Unit =
    install(renderer)

  private var retireFactory = Subscription.EMPTY

  private def install(renderer: com.anjunar.scalaee.ui.component.CellRenderer[A]): Unit = {
    val property = node.cellFactoryProperty()
    retireFactory.unsubscribe()
    retireFactory = CellMountHost.install(this, property) { factory =>
      new jfxc.ListCell[A] {
        private val host = new CellMountHost(this, factory, renderer)
        override protected def updateItem(item: A, empty: Boolean): Unit = {
          super.updateItem(item, empty)
          host.update(item, empty)
        }
      }
    }
  }

  override protected def onDispose(): Unit = {
    retireFactory = Subscription.EMPTY
    itemsGuard.unsubscribe()
    itemsGuard = Subscription.EMPTY
    afterItemsMutation.clear()
    super.onDispose()
  }

}

object ListView {
  /** The same for a list holder, through Property's bridge in the component's scope (13.2). */
  def listView[A](items: ReadOnlyListProperty[A])(body: ListView[A] ?=> Unit)(
      using AbstractComponent
  ): ListView[A] =
    listView[A](items.asObservableList(using FxBridgeScope.componentScope(using summon[AbstractComponent])))(body)

  def listView[A](items: ObservableList[A])(body: ListView[A] ?=> Unit = (_: ListView[A]) ?=> ())(
      using AbstractComponent
  ): ListView[A] =
    DslLayer.child(new ListView[A]) { view ?=>
      view.setItemsList(items)
      body(using view)
    }

  def fixedCellSize[C <: AbstractComponent](using scope: C)(using ev: C <:< ListView[?]): Double =
    ev(scope).node.getFixedCellSize

  def fixedCellSize_=[C <: AbstractComponent](size: Double)(using
      scope: C
  )(using ev: C <:< ListView[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ListView.fixedCellSize")
    n.setFixedCellSize(size)
  }

  /** Keeps the item at the observed index in view, scrolling minimally (like the table cursor):
    * for lists whose cursor lives in a model rather than in the selection.
    */
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def revealIndex[C <: AbstractComponent](index: ReadOnlyProperty[? <: Number])(using
      scope: C
  )(using ev: C <:< ListView[?]): Unit =
    revealIndex[C](index.asObservable(using FxBridgeScope.componentScope(using scope)))

  def revealIndex[C <: AbstractComponent](index: ObservableValue[? <: Number])(using
      scope: C
  )(using ev: C <:< ListView[?]): Unit = {
    val view = ev(scope)
    def reveal(value: Number | Null): Unit =
      if (value != null && !view.isDisposed) {
        val list = view.node
        val i    = value.intValue()
        if (i >= 0 && i < list.getItems.size()) {
          list.lookup(".virtual-flow") match {
            case flow: VirtualFlow[?] =>
              val first = flow.getFirstVisibleCell
              val last  = flow.getLastVisibleCell
              if (first == null || last == null) list.scrollTo(i)
              else if (i <= first.getIndex || i >= last.getIndex) flow.scrollTo(i)
            case _ => list.scrollTo(i)
          }
        }
      }
    view.ownFx(index.subscribe((next: Number) => reveal(next)))
  }
}

class TableView[A]
    extends ControlComponent[jfxc.TableView[A]]
    with HasItems[A]
    with HasSelection[A]
    with NativeListHost[jfxc.TableColumn[A, ?]] {

  private var rawSource: Option[ObservableList[A]] = None
  private var managedItems: Option[SortedList[A]]  = None
  private var externalSortActive: Boolean          = false
  private var itemsGuardSub: Subscription          = Subscription.EMPTY
  private var itemsMutationDepth: Int              = 0
  private val afterItemsMutation                   = mutable.ArrayBuffer.empty[() => Unit]

  private var rowFactoryInstalled = false
  private val rowPseudoRules      = mutable.ArrayBuffer.empty[(PseudoClass, A => Boolean)]
  private val rowUpdateHooks      = mutable.ArrayBuffer.empty[(jfxc.TableRow[A], Option[A], Boolean) => Unit]
  private val rowDoubleClickHooks = mutable.ArrayBuffer.empty[A => Unit]

  override private[ui] def isInItemsMutation: Boolean = itemsMutationDepth > 0

  override private[ui] def indexOfItem(item: A): Int = node.getItems.indexOf(item)

  override private[ui] def onAfterItemsMutation(cb: () => Unit): Subscription = {
    afterItemsMutation += cb
    () => afterItemsMutation -= cb
  }

  override private[ui] def setItemsValues(values: Seq[A]): Unit =
    setItemsList(FxObservables.observableList(values*))

  override protected def createNode(): jfxc.TableView[A]             = new jfxc.TableView[A]()
  override protected def childType: ClassTag[jfxc.TableColumn[A, ?]] =
    classTag[jfxc.TableColumn[A, ?]]
  override protected def nativeChildren: ObservableList[jfxc.TableColumn[A, ?]] = {
    val table = node
    FxThreadGuard.checkNodeMutation(table, "TableView.columns")
    table.getColumns
  }
  override private[ui] def selection: jfxc.MultipleSelectionModel[A] = node.getSelectionModel
  override private[ui] def getItemsList: ObservableList[A]           = node.getItems

  override private[ui] def setItemsList(items: ObservableList[A]): Unit = {
    val table = node
    FxThreadGuard.checkNodeMutation(table, "TableView.items")
    items match {
      case sorted: SortedList[A] if managedItems.contains(sorted) => ()
      case _                                                      =>
        rawSource = Some(items)
        applyCurrentItemsMode()
    }
  }

  private[data] def enableExternalSortMode(): Unit =
    if (!externalSortActive) {
      externalSortActive = true
      if (rawSource.nonEmpty) applyCurrentItemsMode()
    }

  private def applyCurrentItemsMode(): Unit = {
    val table    = node
    val previous = managedItems
    itemsGuardSub.unsubscribe()
    itemsGuardSub = Subscription.EMPTY

    rawSource.foreach { source =>
      // Register pre-listener BEFORE table.setItems so it runs ahead of TableViewSelectionModel's listener.
      val preListener: ListChangeListener[A] = _ => {
        itemsMutationDepth += 1
      }
      val postListener: ListChangeListener[A] = _ => {
        if (itemsMutationDepth > 0) itemsMutationDepth -= 1
        if (itemsMutationDepth == 0 && !isDisposed) {
          afterItemsMutation.toVector.foreach(_.apply())
        }
      }

      source.addListener(preListener)
      try {
        // An IndexList is ordered by definition and may stand for hundreds of millions of rows; a
        // SortedList over it would allocate an index array of that size.
        if (externalSortActive || source.isInstanceOf[IndexList]) {
          table.setItems(source)
          managedItems = None
          previous.foreach(_.comparatorProperty().unbind())
        } else {
          val sorted = new SortedList(source)
          sorted.comparatorProperty().bind(table.comparatorProperty())
          try table.setItems(sorted)
          catch {
            case error: Throwable =>
              sorted.comparatorProperty().unbind()
              throw error
          }
          managedItems = Some(sorted)
          previous.foreach(_.comparatorProperty().unbind())
        }
        source.addListener(postListener)
        itemsGuardSub = () => {
          source.removeListener(preListener)
          source.removeListener(postListener)
          itemsMutationDepth = 0
        }
      } catch {
        case error: Throwable =>
          source.removeListener(preListener)
          throw error
      }
    }
  }

  private[data] def ensureCompositeRowFactory(): Unit =
    if (!rowFactoryInstalled) {
      rowFactoryInstalled = true
      val table = node
      val factory: javafx.util.Callback[jfxc.TableView[A], jfxc.TableRow[A]] = _ => {
        val row = new jfxc.TableRow[A]() {
          override protected def updateItem(item: A, empty: Boolean): Unit = {
            super.updateItem(item, empty)
            val present = !empty && item != null
            var i       = 0
            while (i < rowPseudoRules.length) {
              val (pc, pred) = rowPseudoRules(i)
              pseudoClassStateChanged(pc, present && pred(item))
              i += 1
            }
            val optItem = if (present) Some(item) else None
            var j       = 0
            while (j < rowUpdateHooks.length) {
              rowUpdateHooks(j)(this, optItem, empty)
              j += 1
            }
          }
        }
        row.setOnMouseClicked { event =>
          if (
            event.getButton == MouseButton.PRIMARY &&
            event.getClickCount == 2 &&
            !row.isEmpty &&
            row.getItem != null
          ) {
            val item = row.getItem
            rowDoubleClickHooks.toVector.foreach(_.apply(item))
          }
        }
        row
      }
      table.setRowFactory(factory)
      this.ownFx(() => if (table.getRowFactory eq factory) table.setRowFactory(null))
    }

  private[data] def addRowPseudoRule(pseudo: PseudoClass, predicate: A => Boolean): Subscription = {
    ensureCompositeRowFactory()
    val entry = (pseudo, predicate)
    rowPseudoRules += entry
    node.refresh()
    this.ownFx(() => rowPseudoRules -= entry)
  }

  private[data] def addRowUpdateHook(
      hook: (jfxc.TableRow[A], Option[A], Boolean) => Unit
  ): Subscription = {
    ensureCompositeRowFactory()
    rowUpdateHooks += hook
    node.refresh()
    this.ownFx(() => rowUpdateHooks -= hook)
  }

  private[data] def addRowDoubleClickHook(hook: A => Unit): Subscription = {
    ensureCompositeRowFactory()
    rowDoubleClickHooks += hook
    this.ownFx(() => rowDoubleClickHooks -= hook)
  }

  override protected def onDispose(): Unit = {
    itemsGuardSub.unsubscribe()
    itemsGuardSub = Subscription.EMPTY
    managedItems.foreach(_.comparatorProperty().unbind())
    managedItems = None
    rawSource = None
    afterItemsMutation.clear()
    rowPseudoRules.clear()
    rowUpdateHooks.clear()
    rowDoubleClickHooks.clear()
    super.onDispose()
  }
}

object TableView {
  /** The same for a list holder, through Property's bridge in the component's scope (13.2). */
  def tableView[A](items: ReadOnlyListProperty[A])(
      body: TableView[A] ?=> Unit
  )(using AbstractComponent): TableView[A] =
    tableView[A](items.asObservableList(using FxBridgeScope.componentScope(using summon[AbstractComponent])))(body)

  def tableView[A](items: ObservableList[A])(
      body: TableView[A] ?=> Unit = (_: TableView[A]) ?=> ()
  )(using AbstractComponent): TableView[A] =
    DslLayer.child(new TableView[A]) { table ?=>
      table.setItemsList(items)
      body(using table)
    }

  def fixedCellSize[C <: AbstractComponent](using scope: C)(using ev: C <:< TableView[?]): Double =
    ev(scope).node.getFixedCellSize

  def fixedCellSize_=[C <: AbstractComponent](size: Double)(using
      scope: C
  )(using ev: C <:< TableView[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TableView.fixedCellSize")
    n.setFixedCellSize(size)
  }

  /** What the table shows while it has no rows, e.g. `placeholder { label("Empty")() }`. */
  def placeholder[C <: AbstractComponent](body: AbstractComponent ?=> Unit)(using
      scope: C
  )(using ev: C <:< TableView[?]): FxSlotComponent[Node] = {
    val slot = FxSlotComponent.propertySlot("placeholder", ev(scope).node.placeholderProperty())
    DslLayer.child(slot)(body)(using scope)
  }

  def columnResizePolicy[C <: AbstractComponent, A](
      policy: javafx.util.Callback[jfxc.TableView.ResizeFeatures[?], java.lang.Boolean]
  )(using scope: C)(using ev: C <:< TableView[A]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TableView.columnResizePolicy")
    n.setColumnResizePolicy(policy)
  }

  /** Switches `TableView` from `SortedList` wrapping to direct `items` attachment and delegates
    * header sort clicks to `onSort` via JavaFX's native `sortPolicy`.
    */
  def externalSort[C <: AbstractComponent, A](onSort: Seq[ColumnSort] => Unit)(using
      scope: C
  )(using ev: C <:< TableView[A]): Subscription =
    installExternalSort(ev(scope), None, onSort)

  /** Binds external sorting in both directions: model `sortOrder` drives column header arrows
    * without echo, and user clicks on sortable column headers invoke `onSort`.
    */
  def bindSortOrder[C <: AbstractComponent, A](
      sortOrder: ObservableValue[Seq[ColumnSort]]
  )(onSort: Seq[ColumnSort] => Unit)(using
      scope: C
  )(using ev: C <:< TableView[A]): Subscription =
    installExternalSort(ev(scope), Some(sortOrder), onSort)

  private def installExternalSort[A](
      tv: TableView[A],
      modelSort: Option[ObservableValue[Seq[ColumnSort]]],
      onSort: Seq[ColumnSort] => Unit
  ): Subscription = {
    tv.checkAlive("externalSort")
    val table   = tv.node
    var syncing = false

    tv.enableExternalSortMode()

    def readHeaderSort(): Vector[ColumnSort] =
      table.getSortOrder.asScala.iterator.flatMap { col =>
        val id = Option(col.getId).filter(_.nonEmpty)
        id.map(ColumnSort(_, col.getSortType == jfxc.TableColumn.SortType.DESCENDING))
      }.toVector

    def applyHeaderSort(specs: Seq[ColumnSort]): Unit = {
      val byId = table.getColumns.asScala.iterator
        .filter(c => c.getId != null && c.getId.nonEmpty)
        .map(c => c.getId -> c)
        .toMap
      val resolved = specs.flatMap { spec =>
        byId.get(spec.columnId).map { col =>
          val desired =
            if (spec.descending) jfxc.TableColumn.SortType.DESCENDING
            else jfxc.TableColumn.SortType.ASCENDING
          (col, desired)
        }
      }
      syncing = true
      try {
        resolved.foreach { case (col, sortType) =>
          if (col.getSortType != sortType) col.setSortType(sortType)
        }
        val currentCols = table.getSortOrder.asScala.toVector
        val nextCols    = resolved.map(_._1).toVector
        if (currentCols != nextCols) {
          table.getSortOrder.setAll(nextCols*)
        }
      } finally syncing = false
    }

    val policy: javafx.util.Callback[jfxc.TableView[A], java.lang.Boolean] = _ => {
      if (!syncing && !tv.isDisposed) {
        onSort(readHeaderSort())
      }
      java.lang.Boolean.TRUE
    }
    table.setSortPolicy(policy)

    val modelSub = modelSort match {
      case Some(obs) =>
        obs.subscribe { specs =>
          if (!tv.isDisposed) applyHeaderSort(if (specs == null) Seq.empty else specs)
        }
      case None =>
        Subscription.EMPTY
    }

    // Re-apply sort headers if columns are mounted after `bindSortOrder` inside the builder block.
    val colsListener: ListChangeListener[jfxc.TableColumn[A, ?]] = _ => {
      modelSort.foreach { obs =>
        if (!tv.isDisposed && !syncing) {
          val specs = obs.getValue
          if (specs != null) applyHeaderSort(specs)
        }
      }
    }
    table.getColumns.addListener(colsListener)

    tv.ownFx { () =>
      modelSub.unsubscribe()
      table.getColumns.removeListener(colsListener)
      if (table.getSortPolicy eq policy) {
        table.setSortPolicy(jfxc.TableView.DEFAULT_SORT_POLICY.asInstanceOf[
          javafx.util.Callback[jfxc.TableView[A], java.lang.Boolean]
        ])
      }
    }
  }

  /** Attaches a CSS pseudo-class rule evaluated per `TableRow` in `updateItem`. Optional
    * `refreshOn` observables trigger `table.refresh()` when external state changes.
    */
  def rowPseudoClass[A](
      pseudoClassName: String,
      refreshOn: Observable*
  )(using
      owner: TableView[A],
      scope: AbstractComponent
  )(predicate: A => Boolean): Subscription = {
    val tv      = DslLayer.innermost(owner, scope, "rowPseudoClass")
    val pseudo  = PseudoClass.getPseudoClass(pseudoClassName)
    val ruleSub = tv.addRowPseudoRule(pseudo, predicate)
    val refreshSubs = refreshOn.map { obs =>
      val listener: javafx.beans.InvalidationListener = _ => {
        if (!tv.isDisposed) tv.node.refresh()
      }
      obs.addListener(listener)
      (() => obs.removeListener(listener)): Subscription
    }
    tv.ownFx(() => refreshSubs.foreach(_.unsubscribe()))
    ruleSub
  }

  /** Customizes each `TableRow` during `updateItem` while composing cleanly with `rowPseudoClass`
    * and `onRowDoubleClick`.
    */
  def customizeRow[A](using
      owner: TableView[A],
      scope: AbstractComponent
  )(
      hook: (jfxc.TableRow[A], Option[A], Boolean) => Unit
  ): Subscription =
    DslLayer.innermost(owner, scope, "customizeRow").addRowUpdateHook(hook)

  /** Invoked on primary double-click on a non-empty `TableRow`. */
  def onRowDoubleClick[A](using
      owner: TableView[A],
      scope: AbstractComponent
  )(handler: A => Unit): Subscription =
    DslLayer.innermost(owner, scope, "onRowDoubleClick").addRowDoubleClickHook(handler)

  /** Two-way cursor index binding guarded against transient selection resets during `items`
    * updates, scrolling minimally into view via `VirtualFlow` when outside the visible range.
    */
  def bindCursorIndex[C <: AbstractComponent, A](
      prop: jfxp.Property[Number],
      scrollIntoView: Boolean = true
  )(using scope: C)(using ev: C <:< TableView[A]): Subscription = {
    val tv      = ev(scope)
    val table   = tv.node
    val sel     = table.getSelectionModel
    val focus   = table.getFocusModel
    var syncing = false

    def applyFromProp(): Unit = {
      val desired = if (prop.getValue == null) -1 else prop.getValue.intValue()
      val count   = table.getItems.size()
      if (count == 0 || desired < 0) {
        if (sel.getSelectedIndex >= 0) {
          syncing = true
          try sel.clearSelection()
          finally syncing = false
        }
      } else {
        val clamped = math.min(desired, count - 1)
        syncing = true
        try {
          if (sel.getSelectedIndex != clamped) {
            sel.clearAndSelect(clamped)
          }
          if (focus.getFocusedIndex != clamped) {
            focus.focus(clamped)
          }
          if (scrollIntoView) {
            ensureIndexVisible(table, clamped)
          }
        } finally syncing = false
      }
    }

    applyFromProp()

    val fromProp = prop.subscribe { (_: Number, _: Number) =>
      if (!syncing && !tv.isDisposed) applyFromProp()
    }

    val fromSelection = sel.selectedIndexProperty().subscribe { (_: Number, next: Number) =>
      if (!syncing && !tv.isDisposed && !tv.isInItemsMutation) {
        val idx = if (next == null) -1 else next.intValue()
        if (idx >= 0 || table.getItems.isEmpty) {
          syncing = true
          try prop.setValue(Integer.valueOf(idx))
          finally syncing = false
        }
      }
    }

    val afterItems = tv.onAfterItemsMutation(() => if (!syncing && !tv.isDisposed) applyFromProp())

    tv.ownFx { () =>
      fromProp.unsubscribe()
      fromSelection.unsubscribe()
      afterItems.unsubscribe()
    }
  }

  def scrollToRow[C <: AbstractComponent](index: Int)(using
      scope: C
  )(using ev: C <:< TableView[?]): Unit =
    ensureIndexVisible(ev(scope).node, index)

  /** Edits only the item requested by the caller. Enter yields the proposed text and Escape,
    * focus loss and replacement of a virtualized row cancel the edit. The caller owns the list
    * and decides whether and how to apply the proposal.
    */
  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def bindTextEditing[A](request: ReadOnlyProperty[Option[A]])(
      onFinish: (A, Option[String]) => Unit
  )(using table: TableView[A], column: LightTableColumn[A]): Subscription =
    bindTextEditing[A](request.asObservable(using FxBridgeScope.componentScope(using table)))(onFinish)

  def bindTextEditing[A](request: ObservableValue[Option[A]])(
      onFinish: (A, Option[String]) => Unit
  )(using table: TableView[A], column: LightTableColumn[A]): Subscription = {
    val view = table.node
    val nativeColumn = column.native
    val wasEditable = view.isEditable
    column.enableTextEditing(request, onFinish)
    val changes = request.subscribe { wanted =>
      wanted match {
        case Some(item) =>
          javafx.application.Platform.runLater { () =>
            if (!table.isDisposed && !column.isDisposed && request.getValue.contains(item)) {
              val row = view.getItems.indexOf(item)
              if (row < 0) onFinish(item, None)
              else {
                view.setEditable(true)
                ensureIndexVisible(view, row)
                view.edit(row, nativeColumn)
              }
            }
          }
        case None =>
          if (Option(view.getEditingCell).exists(_.getTableColumn eq nativeColumn)) {
            view.edit(-1, null)
          }
          view.setEditable(wasEditable)
      }
    }
    column.ownFx(() => {
      changes.unsubscribe()
      if (!table.isDisposed && Option(view.getEditingCell).exists(_.getTableColumn eq nativeColumn)) {
        view.edit(-1, null)
        view.setEditable(wasEditable)
      }
    })
  }

  private def ensureIndexVisible(table: jfxc.TableView[?], index: Int): Unit =
    if (index >= 0 && index < table.getItems.size()) {
      table.lookup(".virtual-flow") match {
        case flow: VirtualFlow[?] =>
          val first = flow.getFirstVisibleCell
          val last  = flow.getLastVisibleCell
          if (first == null || last == null) {
            table.scrollTo(index)
          } else if (index < first.getIndex || index > last.getIndex) {
            flow.scrollTo(index)
          }
        case _ =>
          table.scrollTo(index)
      }
    }

  /** Binds the order of columns (identified by non-empty `TableColumn.getId`) in both directions. */
  def bindColumnOrder[C <: AbstractComponent, A](order: jfxp.Property[Seq[String]])(using
      scope: C
  )(using ev: C <:< TableView[A]): Subscription = {
    val tv      = ev(scope)
    val cols    = tv.node.getColumns
    var syncing = false

    def applyOrder(ids: Seq[String]): Unit =
      if (ids != null && ids.nonEmpty && cols.size() > 1) {
        val current = cols.asScala.toVector
        val byId    = current.filter(c => c.getId != null && c.getId.nonEmpty).map(c => c.getId -> c).toMap
        val ordered = ids.flatMap(byId.get).distinct
        val rest    = current.filterNot(ordered.contains)
        val desired = ordered ++ rest
        if (desired.length == current.length && desired.zip(current).exists { case (a, b) => a ne b }) {
          syncing = true
          try cols.setAll(desired*)
          finally syncing = false
        }
      }

    val init = order.getValue
    if (init != null && init.nonEmpty) applyOrder(init)

    val fromProp = order.subscribe { (_: Seq[String], next: Seq[String]) =>
      if (!syncing && !tv.isDisposed && next != null) applyOrder(next)
    }

    val colsListener: ListChangeListener[jfxc.TableColumn[A, ?]] = _ => {
      if (!syncing && !tv.isDisposed) {
        val currentIds = cols.asScala.iterator.map(_.getId).filter(id => id != null && id.nonEmpty).toVector
        if (currentIds.nonEmpty && order.getValue != currentIds) {
          syncing = true
          try order.setValue(currentIds)
          finally syncing = false
        }
      }
    }
    cols.addListener(colsListener)

    tv.ownFx { () =>
      fromProp.unsubscribe()
      cols.removeListener(colsListener)
    }
  }

  /** Mounts a lightweight `TableColumn` backed by a plain `TableCell` (`setText` + optional
    * `graphic` factory per update) without mounting an `AbstractComponent` per cell — suitable for
    * 100,000+ rows in `VirtualFlow`.
    */
  def textColumn[T, A](
      title: T,
      id: String = "",
      sortable: Boolean = false,
      alignment: Pos | Null = null
  )(using
      owner: TableView[A]
  )(extract: A => String)(
      body: LightTableColumn[A] ?=> Unit = (_: LightTableColumn[A]) ?=> ()
  )(using
      scope: AbstractComponent,
      tv: FxTextValue[T]
  ): LightTableColumn[A] = {
    DslLayer.innermostSlotOwner(owner, scope, "textColumn")
    DslLayer.child(new LightTableColumn[A](id, sortable, Option(alignment), extract, (_: A) => null)) { col ?=>
      FxTextValue.applyTo(title)(col.native.setText)
      body(using col)
    }
  }

  /** Variant of [[textColumn]] that also supplies a lightweight per-item graphic `Node`. */
  def iconTextColumn[T, A](
      title: T,
      id: String = "",
      sortable: Boolean = false,
      alignment: Pos | Null = null
  )(using
      owner: TableView[A]
  )(extract: A => String, graphic: A => Node | Null)(
      body: LightTableColumn[A] ?=> Unit = (_: LightTableColumn[A]) ?=> ()
  )(using
      scope: AbstractComponent,
      tv: FxTextValue[T]
  ): LightTableColumn[A] = {
    DslLayer.innermostSlotOwner(owner, scope, "iconTextColumn")
    DslLayer.child(new LightTableColumn[A](id, sortable, Option(alignment), extract, graphic)) { col ?=>
      FxTextValue.applyTo(title)(col.native.setText)
      body(using col)
    }
  }

  def column[T, A](title: T)(using
      owner: TableView[A]
  )(
      render: A => AbstractComponent ?=> Unit
  )(using
      scope: AbstractComponent,
      tv: FxTextValue[T]
  ): TableColumn[A] =
    mountColumn(title, owner, CellRenderer.Declarative(render), None)

  def column[T, A, K](title: T, sortBy: A => K)(using
      owner: TableView[A]
  )(
      render: A => AbstractComponent ?=> Unit
  )(using
      scope: AbstractComponent,
      tv: FxTextValue[T],
      ordering: Ordering[K]
  ): TableColumn[A] =
    mountColumn(title, owner, CellRenderer.Declarative(render), Some(Ordering.by(sortBy)))

  def columnBound[T, A](title: T)(using
      owner: TableView[A]
  )(
      render: ObservableValue[A] => AbstractComponent ?=> Unit
  )(using
      scope: AbstractComponent,
      tv: FxTextValue[T]
  ): TableColumn[A] =
    mountColumn(title, owner, CellRenderer.Bound(render), None)

  def columnBound[T, A, K](title: T, sortBy: A => K)(using
      owner: TableView[A]
  )(
      render: ObservableValue[A] => AbstractComponent ?=> Unit
  )(using
      scope: AbstractComponent,
      tv: FxTextValue[T],
      ordering: Ordering[K]
  ): TableColumn[A] =
    mountColumn(title, owner, CellRenderer.Bound(render), Some(Ordering.by(sortBy)))

  private def mountColumn[A, T](
      title: T,
      owner: TableView[A],
      renderer: CellRenderer[A],
      ordering: Option[Comparator[A]]
  )(using
      scope: AbstractComponent,
      tv: FxTextValue[T]
  ): TableColumn[A] = {
    DslLayer.innermostSlotOwner(owner, scope, "column")
    DslLayer.child(new TableColumn(owner, renderer, ordering)) { column ?=>
      FxTextValue.applyTo(title)(column.native.setText)
    }
  }

  // --- Column configuration DSL ---

  def columnId[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< BaseTableColumn[?]): String =
    Option(ev(scope).native.getId).getOrElse("")

  def columnId_=[C <: AbstractComponent](id: String)(using
      scope: C
  )(using ev: C <:< BaseTableColumn[?]): Unit =
    ev(scope).native.setId(id)

  def columnSortable[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< BaseTableColumn[?]): Boolean =
    ev(scope).native.isSortable

  def columnSortable_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< BaseTableColumn[?]): Unit =
    ev(scope).native.setSortable(value)

  def columnMinWidth[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< BaseTableColumn[?]): Unit =
    ev(scope).native.setMinWidth(value)

  def columnPrefWidth[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< BaseTableColumn[?]): Unit =
    ev(scope).native.setPrefWidth(value)

  def columnMaxWidth[C <: AbstractComponent](value: Double)(using
      scope: C
  )(using ev: C <:< BaseTableColumn[?]): Unit =
    ev(scope).native.setMaxWidth(value)

  def columnVisible[C <: AbstractComponent](using scope: C)(using ev: C <:< BaseTableColumn[?]): Boolean =
    ev(scope).native.isVisible

  def columnVisible_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< BaseTableColumn[?]): Unit =
    ev(scope).native.setVisible(value)

  def columnVisible_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< BaseTableColumn[?], src: FxBooleanSource[S]): Unit = {
    val col = ev(scope)
    col.ownFx(src.observe(value)(v => if (!col.isDisposed) col.native.setVisible(v)))
  }

  def columnStyleClass[C <: AbstractComponent](styleClasses: String*)(using
      scope: C
  )(using ev: C <:< BaseTableColumn[?]): Unit = {
    val list = ev(scope).native.getStyleClass
    styleClasses.foreach(cls => if (!list.contains(cls)) list.add(cls))
  }

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindColumnWidth[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[Double])(using
      scope: C
  )(using ev: C <:< BaseTableColumn[?]): Subscription =
    bindColumnWidth[C](prop.asFxDoubleProperty(using FxBridgeScope.componentScope(using scope)))

  def bindColumnWidth[C <: AbstractComponent](prop: jfxp.Property[Number])(using
      scope: C
  )(using ev: C <:< BaseTableColumn[?]): Subscription = {
    val colComp = ev(scope)
    val col     = colComp.native
    var syncing = false

    val init = if (prop.getValue == null) Double.NaN else prop.getValue.doubleValue()
    if (!init.isNaN && init > 0.0) {
      col.setPrefWidth(init)
    }

    val fromProp = prop.subscribe { (_: Number, next: Number) =>
      if (!syncing && !colComp.isDisposed && next != null) {
        val w = next.doubleValue()
        if (!w.isNaN && w > 0.0) {
          syncing = true
          try col.setPrefWidth(w)
          finally syncing = false
        }
      }
    }

    val fromCol = col.widthProperty().subscribe { (_: Number, next: Number) =>
      if (!syncing && !colComp.isDisposed && next != null) {
        val w = next.doubleValue()
        if (!w.isNaN && w > 0.0) {
          syncing = true
          try prop.setValue(java.lang.Double.valueOf(w))
          finally syncing = false
        }
      }
    }

    colComp.ownFx(Subscription.combine(fromProp, fromCol))
  }
}

abstract class BaseTableColumn[A] extends NativeComponent[jfxc.TableColumn[A, A]]

class LightTableColumn[A] private[data] (
    initialId: String,
    initialSortable: Boolean,
    cellAlignment: Option[Pos],
    extractText: A => String,
    extractGraphic: A => Node | Null
) extends BaseTableColumn[A] {
  private var requested: () => Option[A] = () => None
  private var onFinish: (A, Option[String]) => Unit = (_, _) => ()
  // Text typed into an edit that JavaFX interrupted, with the item it was typed for: an edit of an
  // item showing the same text (the same item, or its replacement after a reload) starts with it.
  private var resume: Option[(A, String)] = None
  // Set while a cell gives up its edit to JavaFX: the focus then leaves the editor without the user.
  private var handingOver = false

  private def canEdit(item: A): Boolean = requested().contains(item)

  private def finishEdit(item: A, text: Option[String]): Unit = {
    resume = None
    onFinish(item, text)
  }

  private def initialText(item: A): String =
    resume.collect { case (typedFor, text) if typedFor == item || extractText(typedFor) == extractText(item) => text }
      .getOrElse(extractText(item))

  private[data] def enableTextEditing(
      request: ObservableValue[Option[A]],
      finish: (A, Option[String]) => Unit
  ): Unit = {
    requested = () => request.getValue
    onFinish = finish
    native.setEditable(true)
    native.setOnEditCommit(_ => ())
  }

  /** An edit ends for the user only by Enter, Escape or focus loss. JavaFX also ends edits on its own:
    * on every change of the table's items (a reloaded list) and when the virtual flow reuses the editing
    * cell for another row. Then the edit goes on — in the cell now showing its row, or once the change is
    * through, again — while the caller still requests an item of the list (the same one or its
    * replacement), with the text typed so far. Otherwise it ends as cancelled.
    */
  private def interrupted(item: A, typed: Option[String], view: jfxc.TableView[A]): Unit = {
    typed.foreach(text => resume = Some(item -> text))
    javafx.application.Platform.runLater { () =>
      if (isDisposed) finishEdit(item, None)
      else if (view.getEditingCell == null) {
        val index = requested().map(view.getItems.indexOf).getOrElse(-1)
        if (index < 0) finishEdit(item, None)
        else view.edit(index, native)
      }
      // Otherwise another cell carries the edit on.
    }
  }

  override protected def createNative(): jfxc.TableColumn[A, A] = {
    val column = new jfxc.TableColumn[A, A]()
    if (initialId.nonEmpty) column.setId(initialId)
    column.setSortable(initialSortable)
    column.setEditable(false)
    column.setCellValueFactory(features => new ReadOnlyObjectWrapper(features.getValue))
    column.setCellFactory { _ =>
      val cell = new jfxc.TableCell[A, A]() {
        private var edited: Option[A] = None
        private var editor: Option[jfxc.TextField] = None
        // Escape or focus loss: the edit ends, whatever the caller still requests.
        private var abandoning = false

        // Re-entrant: cancelling moves the focus to the table, and the editor's focus loss abandons again.
        private def abandon(): Unit = {
          val outer = abandoning
          abandoning = true
          try cancelEdit()
          finally abandoning = outer
        }

        // A reused cell is left to JavaFX: `TableCell.updateEditing` moves the edit with its row.
        override protected def updateItem(item: A, empty: Boolean): Unit = {
          super.updateItem(item, empty)
          if (!isEditing) showItem()
        }

        override def startEdit(): Unit = {
          val item = getItem
          if (item != null && !isEmpty && !isEditing && canEdit(item)) {
            super.startEdit()
            if (isEditing) {
              edited = Some(item)
              val editor = new jfxc.TextField(initialText(item))
              resume = None
              this.editor = Some(editor)
              editor.getStyleClass.add("table-text-editor")
              editor.addEventHandler(javafx.event.ActionEvent.ACTION, event => {
                event.consume()
                edited.foreach { entry =>
                  edited = None
                  this.editor = None
                  val text = editor.getText
                  commitEdit(entry)
                  showItem()
                  finishEdit(entry, Some(text))
                }
              })
              editor.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, event => {
                if (event.getCode == javafx.scene.input.KeyCode.ESCAPE) {
                  event.consume()
                  abandon()
                  if (getTableView != null) getTableView.requestFocus()
                }
              })
              editor.focusedProperty().subscribe { (_: java.lang.Boolean, next: java.lang.Boolean) =>
                if (!next.booleanValue() && !handingOver && (getGraphic eq editor)) abandon()
              }
              setText(null)
              setGraphic(editor)
              editor.selectAll()
              // A cell that the virtual flow builds is not in the scene yet: focus the editor once it is.
              if (editor.getScene != null) editor.requestFocus()
              else
                javafx.application.Platform.runLater { () =>
                  if ((getGraphic eq editor) && isEditing) editor.requestFocus()
                }
            }
          }
        }

        override def cancelEdit(): Unit = {
          val previous = edited
          val typed    = editor.map(_.getText)
          val byUser   = abandoning
          val view     = getTableView
          edited = None
          editor = None
          if (byUser || view == null) {
            super.cancelEdit()
            showItem()
            previous.foreach(item => finishEdit(item, None))
          } else {
            // JavaFX moves the focus from the editor to the table here; that is no focus loss by the user.
            val outer = handingOver
            handingOver = true
            try super.cancelEdit()
            finally handingOver = outer
            showItem()
            // A cell that already took the edit over gets the focus back.
            Option(view.lookup(".table-text-editor")).foreach(_.requestFocus())
            previous.foreach(item => interrupted(item, typed, view))
          }
        }

        private def showItem(): Unit = {
          val item = getItem
          if (isEmpty || item == null) {
            setText(null)
            setGraphic(null)
          } else {
            setText(extractText(item))
            setGraphic(extractGraphic(item))
          }
        }
      }
      cellAlignment.foreach(cell.setAlignment)
      cell
    }
    column
  }
}

class TableColumn[A] private[data] (
    owner: TableView[A],
    renderer: CellRenderer[A],
    ordering: Option[Comparator[A]]
)
    extends BaseTableColumn[A] {
  override protected def createNative(): jfxc.TableColumn[A, A] = {
    val column = new jfxc.TableColumn[A, A]()
    column.setSortable(ordering.isDefined)
    ordering.foreach(column.setComparator)
    column.setCellValueFactory(features => new ReadOnlyObjectWrapper(features.getValue))
    column.setCellFactory { _ =>
      new jfxc.TableCell[A, A] {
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
