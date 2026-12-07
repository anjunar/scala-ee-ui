package com.anjunar.scalaee.ui.javafx.control.container

import com.anjunar.scalaee.property.javafx.{asFxBooleanProperty, asFxDoubleProperty, asFxIntegerProperty}
import com.anjunar.scalaee.property.ReadOnlyListProperty
import com.anjunar.scalaee.property.javafx.asObservableList
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.javafx.component.FxChildHost
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, HostNode, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.control.{ControlComponent, HasContextMenu, HasGraphicSlot, HasText, LabeledComponent}
import com.anjunar.scalaee.ui.javafx.component.{JfxHostNode, ObservableListChildHost, FxSlotComponent}
import com.anjunar.scalaee.ui.javafx.dsl.HasOrientation
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxIntSource, FxObservables, FxThreadGuard}
import javafx.beans.{Observable, property as jfxp}
import javafx.collections.{ListChangeListener, ObservableList}
import javafx.event.{Event, EventHandler}
import javafx.geometry.Orientation
import javafx.scene.{Node, control as jfxc}
import javafx.util.Subscription

import scala.collection.mutable
import scala.jdk.CollectionConverters.*

// --- ScrollPane (Single-Slot ChildHost) ---

class ScrollPane extends ControlComponent[jfxc.ScrollPane] with FxChildHost {
  override protected def createNode(): jfxc.ScrollPane = new jfxc.ScrollPane()

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit = {
    val childNode = ObservableListChildHost.extractNode(child, "ScrollPane")
    FxThreadGuard.checkNodeMutation(node, "ScrollPane.content")
    val existing = node.getContent
    if (existing != null && (existing ne childNode)) {
      throw new IllegalStateException(
        s"ScrollPane already holds content '${existing.getClass.getSimpleName}'."
      )
    }
    node.setContent(childNode)
  }

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = ()

  override private[ui] def detachChild(child: HostNode): Unit = {
    val childNode = ObservableListChildHost.extractNode(child, "ScrollPane")
    if (node.getContent eq childNode) {
      FxThreadGuard.checkNodeMutation(node, "ScrollPane.content")
      node.setContent(null)
    }
  }
}

object ScrollPane {
  def scrollPane(body: ScrollPane ?=> Unit = ())(using AbstractComponent): ScrollPane =
    DslLayer.child(new ScrollPane())(body)

  def fitToWidth[C <: AbstractComponent](using scope: C)(using ev: C <:< ScrollPane): Boolean =
    ev(scope).node.isFitToWidth

  def fitToWidth_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< ScrollPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ScrollPane.fitToWidth")
    n.setFitToWidth(value)
  }

  def fitToHeight[C <: AbstractComponent](using scope: C)(using ev: C <:< ScrollPane): Boolean =
    ev(scope).node.isFitToHeight

  def fitToHeight_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< ScrollPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ScrollPane.fitToHeight")
    n.setFitToHeight(value)
  }

  def hbarPolicy[C <: AbstractComponent](policy: jfxc.ScrollPane.ScrollBarPolicy)(using
      scope: C
  )(using ev: C <:< ScrollPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ScrollPane.hbarPolicy")
    n.setHbarPolicy(policy)
  }

  def vbarPolicy[C <: AbstractComponent](policy: jfxc.ScrollPane.ScrollBarPolicy)(using
      scope: C
  )(using ev: C <:< ScrollPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ScrollPane.vbarPolicy")
    n.setVbarPolicy(policy)
  }

  def pannable[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< ScrollPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "ScrollPane.pannable")
    n.setPannable(value)
  }
}

// --- SplitPane (Multi-Child on getItems) ---

class SplitPane extends ControlComponent[jfxc.SplitPane] with FxChildHost with HasOrientation {
  override protected def createNode(): jfxc.SplitPane = new jfxc.SplitPane()

  override private[ui] def getOrientationValue: Orientation = node.getOrientation
  override private[ui] def setOrientationValue(value: Orientation): Unit = {
    FxThreadGuard.checkNodeMutation(node, "SplitPane.orientation")
    node.setOrientation(value)
  }

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.attach(node, node.getItems, child, before, "SplitPane")

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.move(node, node.getItems, child, before, "SplitPane")

  override private[ui] def detachChild(child: HostNode): Unit =
    ObservableListChildHost.detach(node, node.getItems, child, "SplitPane")
}

object SplitPane {
  def splitPane(body: SplitPane ?=> Unit = ())(using AbstractComponent): SplitPane =
    DslLayer.child(new SplitPane())(body)

  def dividerPositions[C <: AbstractComponent](positions: Double*)(using
      scope: C
  )(using ev: C <:< SplitPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "SplitPane.dividerPositions")
    n.setDividerPositions(positions*)
  }

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindDividerPosition[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[Double])(using
      scope: C
  )(using ev: C <:< SplitPane): Subscription =
    bindDividerPosition[C](prop.asFxDoubleProperty(using FxBridgeScope.componentScope(using scope)))

  def bindDividerPosition[C <: AbstractComponent](prop: jfxp.Property[Number])(using
      scope: C
  )(using ev: C <:< SplitPane): Subscription =
    bindDividerPosition(0, prop)

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindDividerPosition[C <: AbstractComponent](index: Int, prop: com.anjunar.scalaee.property.Property[Double])(using
      scope: C
  )(using ev: C <:< SplitPane): Subscription =
    bindDividerPosition[C](index, prop.asFxDoubleProperty(using FxBridgeScope.componentScope(using scope)))

  def bindDividerPosition[C <: AbstractComponent](index: Int, prop: jfxp.Property[Number])(using
      scope: C
  )(using ev: C <:< SplitPane): Subscription = {
    require(index >= 0, s"Divider index must be >= 0, got $index")
    val sp      = ev(scope)
    val n       = sp.node
    var syncing = false
    var divSub  = Subscription.EMPTY

    def axisSize(): Double =
      if (n.getOrientation == Orientation.VERTICAL) n.getHeight else n.getWidth

    def clamp(v: Number | Null): Double =
      if (v == null || v.doubleValue().isNaN) 0.5
      else math.max(0.0, math.min(1.0, v.doubleValue()))

    def pushModelToDivider(): Unit =
      if (!sp.isDisposed && index < n.getDividers.size()) {
        syncing = true
        try n.getDividers.get(index).setPosition(clamp(prop.getValue))
        finally syncing = false
      }

    def attachDivider(): Unit = {
      divSub.unsubscribe()
      divSub = Subscription.EMPTY
      if (!sp.isDisposed && index < n.getDividers.size()) {
        val divider = n.getDividers.get(index)
        pushModelToDivider()

        divSub = divider.positionProperty().subscribe { (_: Number, next: Number) =>
          if (!syncing && !sp.isDisposed && axisSize() > 0.0 && next != null && !next.doubleValue().isNaN) {
            syncing = true
            try prop.setValue(java.lang.Double.valueOf(clamp(next)))
            finally syncing = false
          }
        }
      }
    }

    attachDivider()

    val dividersListener: ListChangeListener[jfxc.SplitPane.Divider] = _ => {
      if (!sp.isDisposed) attachDivider()
    }
    n.getDividers.addListener(dividersListener)

    val propSub = prop.subscribe { (_: Number, _: Number) =>
      if (!syncing && !sp.isDisposed) pushModelToDivider()
    }

    // SplitPaneSkin multiplies initial position by 0 when attached while width/height == 0;
    // re-apply the model's ratio on skin attachment and when the axis first gains positive size.
    val skinSub = n.skinProperty().subscribe { skin =>
      if (skin != null && !sp.isDisposed) pushModelToDivider()
    }
    val widthSub = n.widthProperty().subscribe { (prev: Number, next: Number) =>
      if (
        !sp.isDisposed &&
        n.getOrientation != Orientation.VERTICAL &&
        (prev == null || prev.doubleValue() <= 0.0) &&
        next != null && next.doubleValue() > 0.0
      ) {
        pushModelToDivider()
      }
    }
    val heightSub = n.heightProperty().subscribe { (prev: Number, next: Number) =>
      if (
        !sp.isDisposed &&
        n.getOrientation == Orientation.VERTICAL &&
        (prev == null || prev.doubleValue() <= 0.0) &&
        next != null && next.doubleValue() > 0.0
      ) {
        pushModelToDivider()
      }
    }

    sp.ownFx { () =>
      n.getDividers.removeListener(dividersListener)
      divSub.unsubscribe()
      propSub.unsubscribe()
      skinSub.unsubscribe()
      widthSub.unsubscribe()
      heightSub.unsubscribe()
    }
  }

  def dividerPositionProperty[C <: AbstractComponent](index: Int = 0)(using
      scope: C
  )(using ev: C <:< SplitPane): jfxp.DoubleProperty = {
    val sp   = ev(scope)
    val divs = sp.node.getDividers
    val init = if (index >= 0 && index < divs.size()) divs.get(index).getPosition else 0.5
    val prop = new jfxp.SimpleDoubleProperty(init)
    bindDividerPosition(index, prop)
    prop
  }

  def resizableWithParent[C <: AbstractComponent](resizable: Boolean)(using
      scope: C
  )(using ev: C <:< com.anjunar.scalaee.ui.javafx.component.NodeComponent[?]): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "SplitPane.resizableWithParent")
    jfxc.SplitPane.setResizableWithParent(n, java.lang.Boolean.valueOf(resizable))
  }
}

// --- TitledPane & Accordion ---

class TitledPane extends LabeledComponent[jfxc.TitledPane] {
  override protected def createNode(): jfxc.TitledPane = new jfxc.TitledPane()

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit = {
    val childNode = ObservableListChildHost.extractNode(child, "TitledPane")
    FxThreadGuard.checkNodeMutation(node, "TitledPane.content")
    val existing = node.getContent
    if (existing != null && (existing ne childNode)) {
      throw new IllegalStateException(
        s"TitledPane already holds content '${existing.getClass.getSimpleName}'."
      )
    }
    node.setContent(childNode)
  }

  override private[ui] def detachChild(child: HostNode): Unit = {
    val childNode = ObservableListChildHost.extractNode(child, "TitledPane")
    if (node.getContent eq childNode) {
      FxThreadGuard.checkNodeMutation(node, "TitledPane.content")
      node.setContent(null)
    }
  }
}

object TitledPane {
  def titledPane[T](title: T)(body: TitledPane ?=> Unit = ())(using
      parent: AbstractComponent,
      tv: FxTextValue[T]
  ): TitledPane =
    DslLayer.child(new TitledPane()) { tp ?=>
      FxTextValue.applyTo(title) { str =>
        if (!tp.isDisposed) tp.setTextValue(str)
      }(using tv, tp)
      body(using tp)
    }

  def expanded[C <: AbstractComponent](using scope: C)(using ev: C <:< TitledPane): Boolean =
    ev(scope).node.isExpanded

  def expanded_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< TitledPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TitledPane.expanded")
    n.setExpanded(value)
  }

  def expanded_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< TitledPane, src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "TitledPane.expanded")
        comp.node.setExpanded(v)
      }
    })
  }

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindExpanded[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[Boolean])(using
      scope: C
  )(using ev: C <:< TitledPane): Subscription =
    bindExpanded[C](prop.asFxBooleanProperty(using FxBridgeScope.componentScope(using scope)))

  def bindExpanded[C <: AbstractComponent](prop: jfxp.BooleanProperty)(using
      scope: C
  )(using ev: C <:< TitledPane): Subscription =
    FxObservables.bindBidirectional(ev(scope).node.expandedProperty(), prop)(using scope)

  def collapsible[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< TitledPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TitledPane.collapsible")
    n.setCollapsible(value)
  }

  def animated[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< TitledPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TitledPane.animated")
    n.setAnimated(value)
  }
}

class Accordion extends ControlComponent[jfxc.Accordion] with FxChildHost {
  override protected def createNode(): jfxc.Accordion = new jfxc.Accordion()

  private def extractTitledPane(host: HostNode): jfxc.TitledPane = host match {
    case jfx: JfxHostNode[?] =>
      jfx.node match {
        case tp: jfxc.TitledPane => tp
        case other               =>
          throw new IllegalArgumentException(
            s"Accordion accepts only titledPane { ... }, got '${other.getClass.getSimpleName}'."
          )
      }
    case other =>
      throw new IllegalArgumentException(
        s"Accordion accepts only titledPane { ... }, got '${other.underlying.getClass.getSimpleName}'."
      )
  }

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit = {
    FxThreadGuard.checkNodeMutation(node, "Accordion.attachChild")
    val tp   = extractTitledPane(child)
    val list = node.getPanes
    if (list.contains(tp)) throw new IllegalArgumentException("Duplicate TitledPane in Accordion.")
    before match {
      case Some(ref) =>
        val idx = list.indexOf(extractTitledPane(ref))
        if (idx >= 0) list.add(idx, tp) else list.add(tp)
      case None =>
        list.add(tp)
    }
  }

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = {
    FxThreadGuard.checkNodeMutation(node, "Accordion.moveChild")
    val tp      = extractTitledPane(child)
    val list    = node.getPanes
    val oldIdx  = list.indexOf(tp)
    if (oldIdx < 0) return
    val destIdx = before.map(r => list.indexOf(extractTitledPane(r))).filter(_ >= 0).getOrElse(list.size())
    val adjIdx  = if (oldIdx < destIdx) destIdx - 1 else destIdx
    if (oldIdx != adjIdx) {
      list.remove(oldIdx)
      list.add(adjIdx, tp)
    }
  }

  override private[ui] def detachChild(child: HostNode): Unit = {
    FxThreadGuard.checkNodeMutation(node, "Accordion.detachChild")
    node.getPanes.remove(extractTitledPane(child))
  }
}

object Accordion {
  def accordion(body: Accordion ?=> Unit = ())(using AbstractComponent): Accordion =
    DslLayer.child(new Accordion())(body)
}

// --- Pagination (lifecycle-safe page factory via Detached FxSlotComponent) ---

class Pagination(pageCount: Int = jfxc.Pagination.INDETERMINATE, initialIndex: Int = 0)
    extends ControlComponent[jfxc.Pagination] {
  override protected def createNode(): jfxc.Pagination =
    new jfxc.Pagination(pageCount, initialIndex)

  private var activePageSlot: Option[FxSlotComponent[Node]] = None

  def installPageFactory(renderPage: Int => AbstractComponent ?=> Unit): Unit = {
    checkAlive("Pagination.pageFactory")
    val pagination = node
    val factory: javafx.util.Callback[Integer, Node] = pageIndex => {
      val previous = activePageSlot
      activePageSlot = None
      previous.foreach(Runtime.unmount)
      if (isDisposed) null
      else {
        var produced: Node | Null = null
        val slot = FxSlotComponent.nodeSlot("Pagination.page", () => produced, node => produced = node)
        DslLayer.detached(slot, this) { mounted ?=> renderPage(pageIndex.intValue())(using mounted) }
        if (produced == null) Runtime.unmount(slot)
        else activePageSlot = Some(slot)
        produced
      }
    }
    pagination.setPageFactory(factory)
    this.ownFx(() => if (pagination.getPageFactory eq factory) pagination.setPageFactory(null))
  }

  override protected def onDispose(): Unit = {
    activePageSlot = None
    super.onDispose()
  }
}

object Pagination {
  def pagination(pageCount: Int = jfxc.Pagination.INDETERMINATE, initialIndex: Int = 0)(
      body: Pagination ?=> Unit = ()
  )(using AbstractComponent): Pagination =
    DslLayer.child(new Pagination(pageCount, initialIndex))(body)

  def pageFactory[C <: AbstractComponent](renderPage: Int => AbstractComponent ?=> Unit)(using
      scope: C
  )(using ev: C <:< Pagination): Unit =
    ev(scope).installPageFactory(renderPage)

  def pageCount[C <: AbstractComponent](value: Int)(using
      scope: C
  )(using ev: C <:< Pagination): Unit =
    ev(scope).node.setPageCount(value)

  def pageCount[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< Pagination, src: FxIntSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value)(v => if (!comp.isDisposed) comp.node.setPageCount(v)))
  }
}

// --- TabPane & non-Node Tab (§3.2, §4.1, §8.3) ---

final class TabHostNode(val tab: jfxc.Tab) extends HostNode {
  override def underlying: jfxc.Tab = tab
}

object TabPane {

  enum RenderMode {
    case Lazy
    case ActiveOnly
    case KeepMounted
  }

  def tabPane(renderMode: RenderMode = RenderMode.Lazy)(
      body: TabPane ?=> Unit = ()
  )(using AbstractComponent): TabPane =
    DslLayer.child(new TabPane(renderMode))(body)

  def tabPane[A](
      items: ObservableList[A],
      renderMode: RenderMode
  )(configure: TabPane ?=> Unit)(
      renderTab: A => (AbstractComponent, TabPane) ?=> Tab
  )(using AbstractComponent): TabPane =
    DslLayer.child(new TabPane(renderMode)) { tp ?=>
      configure(using tp)
      tabs(items)(renderTab)(using tp, tp)
    }

  /** The same for a list holder, through Property's bridge in the component's scope (13.2). */
  def tabPane[A](items: ReadOnlyListProperty[A])(
      renderTab: A => (AbstractComponent, TabPane) ?=> Tab
  )(using AbstractComponent): TabPane =
    tabPane[A](items.asObservableList(using FxBridgeScope.componentScope(using summon[AbstractComponent])))(renderTab)

  def tabPane[A](items: ObservableList[A])(
      renderTab: A => (AbstractComponent, TabPane) ?=> Tab
  )(using AbstractComponent): TabPane =
    tabPane(items, RenderMode.Lazy)(_ ?=> ())(renderTab)

  /** The same for a list holder, through Property's bridge in the component's scope (13.2). */
  def tabs[A](items: ReadOnlyListProperty[A])(
      renderTab: A => (AbstractComponent, TabPane) ?=> Tab
  )(using scope: AbstractComponent, owner: TabPane): AbstractComponent =
    tabs[A](items.asObservableList(using FxBridgeScope.componentScope(using scope)))(renderTab)

  def tabs[A](items: ObservableList[A])(
      renderTab: A => (AbstractComponent, TabPane) ?=> Tab
  )(using scope: AbstractComponent, owner: TabPane): AbstractComponent = {
    val pane = DslLayer.innermostSlotOwner(owner, scope, "tabs")
    DslLayer.child(new TabListHost(pane, items, renderTab))(_ ?=> ())(using scope)
  }

  def tab[T](title: T, closable: Boolean = false)(
      contentBody: AbstractComponent ?=> Unit
  )(using scope: AbstractComponent, owner: TabPane, tv: FxTextValue[T]): Tab = {
    val pane    = DslLayer.innermostSlotOwner(owner, scope, "tab")
    val tabComp = new Tab(pane, closable, Some(contentBody))
    DslLayer.child(tabComp) { t ?=>
      FxTextValue.applyTo(title) { str =>
        if (!t.isDisposed) t.setTextValue(str)
      }(using tv, t)
    }(using scope)
  }

  /** Rich tab builder whose body configures the [[Tab]] itself (`tabClosable`, `onTabCloseRequest`,
    * `onTabClose`, `contextMenu`, `graphic`, and `tabContent`).
    */
  def tabItem[T](title: T, closable: Boolean = false)(
      configure: Tab ?=> Unit
  )(using scope: AbstractComponent, owner: TabPane, tv: FxTextValue[T]): Tab = {
    val pane    = DslLayer.innermostSlotOwner(owner, scope, "tabItem")
    val tabComp = new Tab(pane, closable, None)
    DslLayer.child(tabComp) { t ?=>
      FxTextValue.applyTo(title) { str =>
        if (!t.isDisposed) t.setTextValue(str)
      }(using tv, t)
      configure(using t)
    }(using scope)
  }

  def tabContent[C <: AbstractComponent](body: AbstractComponent ?=> Unit)(using
      scope: C
  )(using ev: C <:< Tab): Unit =
    ev(scope).installContentBody(body)

  def tabClosable[C <: AbstractComponent](using scope: C)(using ev: C <:< Tab): Boolean =
    ev(scope).fxTab.isClosable

  def tabClosable_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< Tab): Unit =
    ev(scope).fxTab.setClosable(value)

  def tabClosable_=[C <: AbstractComponent, S <: Observable](value: S)(using
      scope: C
  )(using ev: C <:< Tab, src: FxBooleanSource[S]): Unit = {
    val t = ev(scope)
    t.ownFx(src.observe(value)(v => if (!t.isDisposed) t.fxTab.setClosable(v)))
  }

  /** Registers a vetoable handler for `Tab.TAB_CLOSE_REQUEST_EVENT`. Returning `false` consumes the
    * event and keeps the tab open.
    */
  def onTabCloseRequest[C <: AbstractComponent](allowClose: () => Boolean)(using
      scope: C
  )(using ev: C <:< Tab): Subscription = {
    val t                             = ev(scope)
    val native                        = t.fxTab
    val handler: EventHandler[Event]  = event => {
      if (!allowClose()) event.consume()
    }
    native.addEventHandler(jfxc.Tab.TAB_CLOSE_REQUEST_EVENT, handler)
    t.ownFx(() => native.removeEventHandler(jfxc.Tab.TAB_CLOSE_REQUEST_EVENT, handler))
  }

  /** Intercepts native tab close (`event.consume()`) and delegates closing to the model. */
  def onTabClose[C <: AbstractComponent](delegate: () => Unit)(using
      scope: C
  )(using ev: C <:< Tab): Subscription =
    onTabCloseRequest { () =>
      delegate()
      false
    }

  def tabClosingPolicy[C <: AbstractComponent](policy: jfxc.TabPane.TabClosingPolicy)(using
      scope: C
  )(using ev: C <:< TabPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TabPane.tabClosingPolicy")
    n.setTabClosingPolicy(policy)
  }

  def tabDragPolicy[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< TabPane): jfxc.TabPane.TabDragPolicy =
    ev(scope).node.getTabDragPolicy

  def tabDragPolicy_=[C <: AbstractComponent](policy: jfxc.TabPane.TabDragPolicy)(using
      scope: C
  )(using ev: C <:< TabPane): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TabPane.tabDragPolicy")
    n.setTabDragPolicy(policy)
  }

  /** Enables `TabDragPolicy.REORDER` and notifies `(fromIndex, toIndex)` when the user drags a tab. */
  def onTabReorder[C <: AbstractComponent](handler: (Int, Int) => Unit)(using
      scope: C
  )(using ev: C <:< TabPane): Subscription = {
    val tp = ev(scope)
    FxThreadGuard.checkNodeMutation(tp.node, "TabPane.onTabReorder")
    tp.node.setTabDragPolicy(jfxc.TabPane.TabDragPolicy.REORDER)
    tp.registerReorderHandler(handler)
  }

  def selectedTabIndex[C <: AbstractComponent](using scope: C)(using ev: C <:< TabPane): Int =
    ev(scope).node.getSelectionModel.getSelectedIndex

  def selectedTabIndex_=[C <: AbstractComponent](index: Int)(using
      scope: C
  )(using ev: C <:< TabPane): Unit =
    ev(scope).node.getSelectionModel.select(index)

  def selectedTabIndex_=[C <: AbstractComponent, S <: Observable](indexSource: S)(using
      scope: C
  )(using ev: C <:< TabPane, src: FxIntSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(indexSource) { idx =>
      if (!comp.isDisposed) comp.node.getSelectionModel.select(idx)
    })
  }

  /** The same for a holder: the bridge's JavaFX property, owned by the component (13.2). */
  def bindSelectedTabIndex[C <: AbstractComponent](prop: com.anjunar.scalaee.property.Property[Int])(using
      scope: C
  )(using ev: C <:< TabPane): Subscription =
    bindSelectedTabIndex[C](prop.asFxIntegerProperty(using FxBridgeScope.componentScope(using scope)))

  def bindSelectedTabIndex[C <: AbstractComponent](prop: jfxp.Property[Number])(using
      scope: C
  )(using ev: C <:< TabPane): Subscription = {
    val tp      = ev(scope)
    val model   = tp.node.getSelectionModel
    var syncing = false

    def applyFromProp(): Unit = {
      val target = if (prop.getValue == null) -1 else prop.getValue.intValue()
      val count  = tp.node.getTabs.size()
      if (count > 0 && target >= 0 && target < count && model.getSelectedIndex != target) {
        syncing = true
        try model.select(target)
        finally syncing = false
      }
    }

    applyFromProp()

    val fromProp = prop.subscribe { (_: Number, _: Number) =>
      if (!syncing && !tp.isDisposed) applyFromProp()
    }
    val fromPane = model.selectedIndexProperty().subscribe { (_: Number, next: Number) =>
      if (!syncing && !tp.isDisposed && !tp.isInStructuralMutation) {
        val idx = if (next == null) -1 else next.intValue()
        if (idx >= 0) {
          syncing = true
          try prop.setValue(Integer.valueOf(idx))
          finally syncing = false
        }
      }
    }
    val afterMutation = tp.onAfterStructuralMutation(() => if (!syncing && !tp.isDisposed) applyFromProp())

    tp.ownFx { () =>
      fromProp.unsubscribe()
      fromPane.unsubscribe()
      afterMutation.unsubscribe()
    }
  }
}

private[container] final class TabListHost[A](
    ownerPane: TabPane,
    items: ObservableList[A],
    renderTab: A => (AbstractComponent, TabPane) ?=> Tab
) extends AbstractCustomComponent {

  private final class TabEntry(val value: A) extends AbstractCustomComponent {
    var mountedTab: Tab | Null = null
    override def compose(): Unit =
      mountedTab = renderTab(value)(using this, ownerPane)
  }

  private val entries     = mutable.ArrayBuffer.empty[TabEntry]
  private var reconciling = false

  private def sameItem(a: A, b: A): Boolean =
    (a.asInstanceOf[AnyRef] eq b.asInstanceOf[AnyRef]) || a == b

  override def compose(): Unit = {
    reconcile()

    val itemsListener: ListChangeListener[A] = _ => {
      if (!isDisposed) reconcile()
    }
    items.addListener(itemsListener)

    val nativeTabs = ownerPane.node.getTabs
    val dragListener: ListChangeListener[jfxc.Tab] = _ => {
      if (!isDisposed && !reconciling && !ownerPane.isInStructuralMutation) {
        checkNativeDragReorder()
      }
    }
    nativeTabs.addListener(dragListener)

    this.ownFx { () =>
      items.removeListener(itemsListener)
      nativeTabs.removeListener(dragListener)
      entries.clear()
    }
  }

  private def reconcile(): Unit = {
    reconciling = true
    ownerPane.withStructuralMutation {
      try {
        val target   = items.asScala.toVector
        val usedNext = new Array[Boolean](target.length)
        val matched  = new Array[Int](entries.length)

        var i = 0
        while (i < entries.length) {
          val curVal = entries(i).value
          var found  = -1
          var j      = 0
          // Prefer reference identity first, then structural equality.
          while (j < target.length && found < 0) {
            if (!usedNext(j) && (curVal.asInstanceOf[AnyRef] eq target(j).asInstanceOf[AnyRef])) {
              found = j
              usedNext(j) = true
            }
            j += 1
          }
          if (found < 0) {
            j = 0
            while (j < target.length && found < 0) {
              if (!usedNext(j) && curVal == target(j)) {
                found = j
                usedNext(j) = true
              }
              j += 1
            }
          }
          matched(i) = found
          i += 1
        }

        // 1. Unmount removed tabs in reverse order.
        i = entries.length - 1
        while (i >= 0) {
          if (matched(i) < 0) {
            val removed = entries.remove(i)
            Runtime.unmount(removed)
          }
          i -= 1
        }

        // 2. Reorder surviving tabs if their relative target indices changed.
        val survivingWithTarget = entries.iterator.map { entry =>
          var j   = 0
          var pos = -1
          // Re-compute relative target position among matched indices.
          entry
        }.toVector
        if (entries.length > 1) {
          val usedForOrder = new Array[Boolean](target.length)
          val keyed        = entries.map { entry =>
            var j   = 0
            var idx = -1
            while (j < target.length && idx < 0) {
              if (!usedForOrder(j) && sameItem(entry.value, target(j))) {
                idx = j
                usedForOrder(j) = true
              }
              j += 1
            }
            (idx, entry)
          }
          val sorted = keyed.sortBy(_._1).map(_._2)
          if (sorted.zip(entries).exists { case (a, b) => a ne b }) {
            Runtime.reorderChildren(this, sorted.toSeq)
            entries.clear()
            entries ++= sorted
          }
        }

        // 3. Mount newly added tabs at their exact indices.
        var cursor = 0
        while (cursor < target.length) {
          if (cursor < entries.length && sameItem(entries(cursor).value, target(cursor))) {
            cursor += 1
          } else {
            val fresh = new TabEntry(target(cursor))
            Runtime.mount(fresh, this, cursor)
            entries.insert(cursor, fresh)
            cursor += 1
          }
        }
      } finally {
        reconciling = false
      }
    }
  }

  private def checkNativeDragReorder(): Unit = {
    val nativeTabs = ownerPane.node.getTabs
    if (nativeTabs.size() != entries.length || entries.length <= 1) return

    val expected = entries.iterator.map(e => Option(e.mountedTab).map(_.fxTab).orNull).toVector
    if (expected.contains(null)) return
    val current = nativeTabs.asScala.toVector
    if (current.zip(expected).forall { case (a, b) => a eq b }) return
    if (current.toSet != expected.toSet) return

    var firstDiff = 0
    while (firstDiff < expected.length && (expected(firstDiff) eq current(firstDiff))) firstDiff += 1
    var lastDiff = expected.length - 1
    while (lastDiff > firstDiff && (expected(lastDiff) eq current(lastDiff))) lastDiff -= 1

    val movePair: Option[(Int, Int)] =
      if (current(lastDiff) eq expected(firstDiff)) Some((firstDiff, lastDiff))
      else if (current(firstDiff) eq expected(lastDiff)) Some((lastDiff, firstDiff))
      else None

    // Restore expected order via in-place permutation before notifying the model so
    // Runtime.reorderChildren sees a consistent host without firing Tab.CLOSED_EVENT.
    reconciling = true
    ownerPane.withStructuralMutation {
      try {
        val selected = ownerPane.node.getSelectionModel.getSelectedItem
        val indexMap = expected.zipWithIndex.toMap
        javafx.collections.FXCollections.sort(
          nativeTabs,
          (a: jfxc.Tab, b: jfxc.Tab) => Integer.compare(indexMap.getOrElse(a, 0), indexMap.getOrElse(b, 0))
        )
        if (selected != null) ownerPane.node.getSelectionModel.select(selected)
      } finally {
        reconciling = false
      }
    }

    movePair.foreach { case (from, to) =>
      ownerPane.notifyTabReorder(from, to)
    }
  }
}

class TabPane(val renderMode: TabPane.RenderMode = TabPane.RenderMode.Lazy)
    extends ControlComponent[jfxc.TabPane]
    with FxChildHost {

  private val registeredTabs          = mutable.LinkedHashMap.empty[jfxc.Tab, Tab]
  private var structuralDepth         = 0
  private val afterMutationCallbacks  = mutable.ArrayBuffer.empty[() => Unit]
  private val reorderHandlers         = mutable.ArrayBuffer.empty[(Int, Int) => Unit]

  private[container] def isInStructuralMutation: Boolean = structuralDepth > 0

  private[container] def withStructuralMutation[R](body: => R): R = {
    structuralDepth += 1
    try body
    finally {
      structuralDepth -= 1
      if (structuralDepth == 0 && !isDisposed) {
        afterMutationCallbacks.toVector.foreach(_.apply())
      }
    }
  }

  private[container] def onAfterStructuralMutation(cb: () => Unit): Subscription = {
    afterMutationCallbacks += cb
    () => afterMutationCallbacks -= cb
  }

  private[container] def registerReorderHandler(handler: (Int, Int) => Unit): Subscription = {
    reorderHandlers += handler
    this.ownFx(() => reorderHandlers -= handler)
  }

  private[container] def notifyTabReorder(from: Int, to: Int): Unit =
    reorderHandlers.toVector.foreach(_.apply(from, to))

  override protected def createNode(): jfxc.TabPane = {
    val tp = new jfxc.TabPane()
    tp.setTabClosingPolicy(jfxc.TabPane.TabClosingPolicy.SELECTED_TAB)
    tp
  }

  override def afterCompose(): Unit = {
    this.ownFx {
      node.getSelectionModel.selectedItemProperty().subscribe { selectedFxTab =>
        if (!isDisposed) syncTabLifecycles(Option(selectedFxTab))
      }
    }
    syncTabLifecycles(Option(node.getSelectionModel.getSelectedItem))
  }

  private[container] def syncTabLifecycles(selectedFxTab: Option[jfxc.Tab]): Unit =
    renderMode match {
      case TabPane.RenderMode.KeepMounted =>
        registeredTabs.valuesIterator.foreach(_.ensureContentMounted())
      case TabPane.RenderMode.Lazy =>
        selectedFxTab.flatMap(registeredTabs.get).foreach(_.ensureContentMounted())
      case TabPane.RenderMode.ActiveOnly =>
        registeredTabs.foreach { case (fxTab, tabComp) =>
          if (selectedFxTab.exists(_ eq fxTab)) tabComp.ensureContentMounted()
          else tabComp.ensureContentUnmounted()
        }
    }

  private def extractTab(host: HostNode): jfxc.Tab = host match {
    case th: TabHostNode => th.tab
    case other           =>
      throw new IllegalArgumentException(
        s"TabPane accepts only tab { ... }, got '${other.underlying.getClass.getSimpleName}'."
      )
  }

  private[container] def registerTab(fxTab: jfxc.Tab, comp: Tab): Unit = {
    registeredTabs.put(fxTab, comp)
    if (isBound) {
      syncTabLifecycles(Option(node.getSelectionModel.getSelectedItem))
    }
  }

  private[container] def unregisterTab(fxTab: jfxc.Tab): Unit =
    registeredTabs.remove(fxTab)

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    withStructuralMutation {
      FxThreadGuard.checkNodeMutation(node, "TabPane.attachChild")
      val fxTab = extractTab(child)
      val tabs  = node.getTabs
      if (tabs.contains(fxTab)) throw new IllegalArgumentException("Duplicate Tab in TabPane.")
      before match {
        case Some(ref) =>
          val idx = tabs.indexOf(extractTab(ref))
          if (idx >= 0) tabs.add(idx, fxTab) else tabs.add(fxTab)
        case None =>
          tabs.add(fxTab)
      }
    }

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    withStructuralMutation {
      FxThreadGuard.checkNodeMutation(node, "TabPane.moveChild")
      val fxTab   = extractTab(child)
      val tabs    = node.getTabs
      val oldIdx  = tabs.indexOf(fxTab)
      if (oldIdx >= 0) {
        val destIdx = before.map(r => tabs.indexOf(extractTab(r))).filter(_ >= 0).getOrElse(tabs.size())
        val adjIdx  = if (oldIdx < destIdx) destIdx - 1 else destIdx
        if (oldIdx != adjIdx) {
          val wasSelected = node.getSelectionModel.getSelectedItem eq fxTab
          val desired     = tabs.asScala.toBuffer
          desired.remove(oldIdx)
          desired.insert(adjIdx, fxTab)
          val indexMap = desired.zipWithIndex.toMap
          javafx.collections.FXCollections.sort(
            tabs,
            (a: jfxc.Tab, b: jfxc.Tab) => Integer.compare(indexMap.getOrElse(a, 0), indexMap.getOrElse(b, 0))
          )
          if (wasSelected) node.getSelectionModel.select(fxTab)
        }
      }
    }

  override private[ui] def detachChild(child: HostNode): Unit =
    withStructuralMutation {
      FxThreadGuard.checkNodeMutation(node, "TabPane.detachChild")
      val fxTab = extractTab(child)
      registeredTabs.remove(fxTab)
      node.getTabs.remove(fxTab)
    }

  override protected def onDispose(): Unit = {
    registeredTabs.clear()
    afterMutationCallbacks.clear()
    reorderHandlers.clear()
    super.onDispose()
  }
}

class Tab private[container] (
    ownerPane: TabPane,
    initialClosable: Boolean,
    initialContentBody: Option[AbstractComponent ?=> Unit]
) extends AbstractComponent
    with HasText
    with HasGraphicSlot
    with HasContextMenu {

  private var tabRef: jfxc.Tab | Null                        = null
  private var contentBodyOpt: Option[AbstractComponent ?=> Unit] = initialContentBody
  private var contentSlot: Option[FxSlotComponent[Node]]       = None
  private var closedHandler: EventHandler[Event] | Null      = null

  final def fxTab: jfxc.Tab = {
    checkAlive("fxTab")
    Option(tabRef).getOrElse(throw new IllegalStateException("Tab not mounted."))
  }

  override final def isVirtual: Boolean = false

  override private[ui] def createHostNode(): HostNode = {
    val t = new jfxc.Tab()
    t.setClosable(initialClosable)
    tabRef = t

    val onClosed: EventHandler[Event] = _ => {
      if (isBound && !isDisposed && !ownerPane.isInStructuralMutation) {
        Runtime.unmount(this)
      }
    }
    closedHandler = onClosed
    t.addEventHandler(jfxc.Tab.CLOSED_EVENT, onClosed)

    new TabHostNode(t)
  }

  override def compose(): Unit =
    ownerPane.registerTab(fxTab, this)

  private[container] def installContentBody(body: AbstractComponent ?=> Unit): Unit = {
    checkAlive("tabContent")
    require(contentBodyOpt.isEmpty, "Tab already defines tabContent.")
    contentBodyOpt = Some(body)
    if (ownerPane.isBound && !ownerPane.isDisposed) {
      ownerPane.syncTabLifecycles(Option(ownerPane.node.getSelectionModel.getSelectedItem))
    }
  }

  private[container] def ensureContentMounted(): Unit =
    if (!isDisposed && contentSlot.isEmpty) {
      contentBodyOpt.foreach { body =>
        val slot = FxSlotComponent.propertySlot("Tab.content", fxTab.contentProperty())
        try DslLayer.child(slot) { mountedSlot ?=>
          contentSlot = Some(mountedSlot)
          body(using mountedSlot)
        }(using this)
        catch {
          case error: Throwable =>
            if (contentSlot.contains(slot)) contentSlot = None
            throw error
        }
      }
    }

  private[container] def ensureContentUnmounted(): Unit =
    contentSlot.foreach { slot =>
      contentSlot = None
      if (slot.isBound && !slot.isDisposed) {
        Runtime.unmount(slot)
      }
    }

  override private[ui] def getTextValue: String = Option(fxTab.getText).getOrElse("")
  override private[ui] def setTextValue(value: String): Unit = fxTab.setText(value)

  override private[ui] def graphicProperty: jfxp.Property[Node] = fxTab.graphicProperty()

  override private[ui] def contextMenuProperty: jfxp.ObjectProperty[jfxc.ContextMenu] =
    fxTab.contextMenuProperty()

  override protected def onDispose(): Unit = {
    contentSlot = None
    contentBodyOpt = None
    val t = tabRef
    val h = closedHandler
    closedHandler = null
    tabRef = null
    if (t != null) {
      ownerPane.unregisterTab(t)
      if (h != null) t.removeEventHandler(jfxc.Tab.CLOSED_EVENT, h)
      t.setContextMenu(null)
      t.setContent(null)
      t.setGraphic(null)
    }
    super.onDispose()
  }
}
