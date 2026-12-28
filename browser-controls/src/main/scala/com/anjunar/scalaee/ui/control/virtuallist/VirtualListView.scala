package com.anjunar.scalaee.ui.control.virtuallist

import com.anjunar.scalaee.ui.control.data.ListDataSource
import com.anjunar.scalaee.ui.browser.{Css, Engine, HostElement, Rendering}
import com.anjunar.scalaee.ui.control.virtualized.{CollectionDisplayMode, CrawlableCollection, MeasuredRowGeometry, VirtualizedCollection}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.control.data.RemoteSort
import com.anjunar.scalaee.ui.html.ClassDsl.{addClass, classIf, classes}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.{on, onClick}
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.html.{Div, ElementComponent}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.property.*
import com.anjunar.scalaee.ui.statement.foreach
import org.scalajs.dom

import scala.collection.mutable
import scala.concurrent.ExecutionContext
import scala.concurrent.Future

final class VirtualListView[T] private (
    source: ListDataSource[T],
    configure: VirtualListView[T] ?=> Unit
) extends VirtualizedCollection[T](source),
      CrawlableCollection[T] {

  private given ExecutionContext = Engine.executionContext

  override val tagName: String = "div"

  val estimateHeightProperty: Property[Double] = Property(44.0)
  val overscanPxProperty: Property[Double]     = Property(240.0)
  val headerRowsProperty: Property[Int]        = Property(0)

  /** The mounted window as absolute slots. A slot carries only its identity -- index and item -- so
    * a cell stays mounted while its item is unchanged. Its position is not part of the slot:
    * [[VirtualListCell]] binds `top` to [[itemStateRevisionProperty]], so a measurement moves the
    * cells below it without remounting them. Before this, the slot carried `top` and `height` and
    * the window was republished whole, which remounted every visible cell on every measurement.
    */
  private val visibleSlotsProperty = ListProperty[VirtualListView.VisibleSlot[T]]()
  private val headerHeightProperty = Property(0.0)

  /** Measured heights, one column. The same geometry can serve TableView's optional variable-row
    * mode; shared scrolling and loading remain in VirtualizedCollection and CrawlableCollection.
    */
  override protected val geometry: MeasuredRowGeometry =
    new MeasuredRowGeometry(
      estimateHeight = () => estimateHeight,
      headerHeightValue = () => headerHeight,
      overscanPx = () => overscanPxProperty.get
    )

  override protected def crawlControlName: String = "VirtualListView"
  override protected def crawlDefaultLimit: Int   = VirtualListView.defaultLimit
  override protected def pagingUrlKey: String     = crawlIdProperty.get.getOrElse("list")

  private var tailPaddingItems                                          = defaultTailPadding
  private var cellRendererBody: Option[VirtualListView.Renderer[T]]     = None
  private var headerBody: Option[AbstractComponent ?=> Unit] = None
  private var headerComponent: Div | Null                               = null
  private var rowsSurface: Div | Null                                   = null
  private var compositionReady                                          = false
  private val mountedCells            = mutable.Map.empty[Int, VirtualListCell[T]]
  private var mountedCellMeasureFrame = 0

  def items: ListDataSource[T] = dataSource

  def setRenderer(renderer: VirtualListView.Renderer[T]): Unit = {
    cellRendererBody = Option(renderer)
    if (compositionReady) {
      // Mounted cells composed the previous renderer; only a remount picks up the new one.
      visibleSlotsProperty.clear()
      refreshItemState()
    }
  }

  def getRenderer: VirtualListView.Renderer[T] =
    cellRendererBody.getOrElse(VirtualListView.emptyRenderer[T])

  private[control] def setHeader(
      body: AbstractComponent ?=> Unit
  ): Unit =
    headerBody = Some(body)

  def refresh(): Unit = refreshItemState()

  def scrollTo(index: Int): Unit = {
    val total = renderableCount
    if (total > 0) {
      val clamped       = math.max(0, math.min(total - 1, index))
      val nextScrollTop = geometry.topForIndex(clamped)
      scrollTopProperty.set(nextScrollTop)
      scrollViewportTo(nextScrollTop)
      seekRow(clamped)
    }
  }

  override def compose(): Unit = {
    browserRendering = Rendering.isBrowser(using this)
    hydrating = Rendering.isHydrating(using this)

    // Structural configuration must be complete before Foreach claims its
    // SSR or hydration range.
    configure(using this)
    initializeCrawlState()
    initializeUrlState()
    startAtKeptPlace()
    installObservers()

    DslLayer.render(this) {
      addClass("ui-virtual-list")
      resolvedCrawlId.foreach(setAttribute("id", _))
      classIf("ui-virtual-list-loading", remoteStateRevisionProperty.map(_ => remoteLoading))
      classIf("ui-virtual-list-error", remoteStateRevisionProperty.map(_ => remoteError.nonEmpty))
      style {
        display = "flex"
        flexDirection = "column"
        width = "100%"
        height = "100%"
        minWidth = "0"
        minHeight = "0"
        overflow = "hidden"
        position = "relative"
      }

      viewportComponent = div {
        classes = Seq("ui-virtual-list-viewport")
        style {
          width = "100%"
          flex = "1 1 auto"
          minHeight = "0"
          overflow = displayModeProperty.map {
            case CollectionDisplayMode.Paging    => "hidden"
            case CollectionDisplayMode.Scrolling => "auto"
          }
          position = "relative"
        }

        on("scroll")(scrolled)

        div {
          classes = Seq("ui-virtual-list-content")
          style {
            width = "100%"
            minHeight = "100%"
          }

          headerComponent = div {
            classes = Seq("ui-virtual-list-header-slot")
            style {
              width = "100%"
              minHeight = itemStateRevisionProperty.map(_ => Css.px(declaredHeaderHeight))
              boxSizing = "border-box"
            }
            headerBody.foreach { body => body }
          }

          rowsSurface = div {
            classes = Seq("ui-virtual-list-items-surface")
            style {
              position = "relative"
              width = "100%"
              minHeight = "100%"
              if (browserRendering) {
                height = itemStateRevisionProperty.map(_ => Css.px(contentHeight))
              }
            }

            renderRows {
              foreach(visibleSlotsProperty) { slot =>
                VirtualListCell.virtualListCell[T](this, slot) {}
              }
            }
          }

        }
      }

      renderPagingFooter("ui-virtual-list")
    }

    compositionReady = true
  }

  override def afterCompose(): Unit =
    if (browserRendering) {
      initializeBrowserCrawlState()
      enableDefaultBrowserScrolling()
      scheduleViewportMeasure()
      observeHeaderHeight(headerComponent, headerHeightProperty)
      observeViewportSize()
      own(Subscription.onClose {
        if (mountedCellMeasureFrame != 0) dom.window.cancelAnimationFrame(mountedCellMeasureFrame)
        mountedCellMeasureFrame = 0
      })
    } else if (isServed) {
      if (hasKeeper) initializeBrowserCrawlState()
      observeHeaderHeight(headerComponent, headerHeightProperty)
      observeServedViewport(rowsSurface.nn)
      onRowsMeasured { measured =>
        applyMeasurements(measured.map((index, _, height) => index -> height))
        persistVisibleScrollOffset()
      }
    }

  private def installObservers(): Unit = {
    own(displayModeProperty.onChange((_, _) => refreshItemState()))
    own(pageSizeProperty.onChange { (_, _) =>
      pageIndexProperty.set(0)
      refreshItemState()
    })
    own(pageIndexProperty.onChange((_, _) => refreshItemState()))
    own(scrollTopProperty.onChange { (_, _) =>
      recomputeVisible()
      persistVisibleScrollOffset()
    })
    own(viewportHeightProperty.onChange((_, _) => recomputeVisible()))
    own(overscanPxProperty.onChange((_, _) => recomputeVisible()))
    own(headerRowsProperty.onChange((_, _) => refreshItemState()))
    own(prefetchItemsProperty.onChange((_, _) => recomputeVisible()))
    own(crawlableProperty.onChange((_, _) => refreshConfiguredCrawlState()))
    own(crawlIdProperty.onChange((_, _) => refreshConfiguredCrawlState()))
    own(estimateHeightProperty.onChange { (_, _) =>
      resetMeasurements()
      refreshItemState()
    })
    own(headerHeightProperty.onChange((_, _) => refreshItemState()))
    installItemObservers()
  }

  /** Releasing hydration may move the surface from the server's absolute crawl slice to a layout
    * relative to the page. The cells follow the geometry revision, so the release publishes one.
    */
  override protected def onViewportMeasured(): Unit = {
    val releasingHydration = hydrating
    super.onViewportMeasured()
    if (releasingHydration && !hydrating) bumpItemState()
  }

  override protected def recomputeVisible(): Unit = {
    geometry.rebuildPrefixIfDirty()
    val total = displayItemCount

    if (total <= 0) {
      visibleSlotsProperty.clear()
      setSpaces(0, 0)
    } else {
      val (start, end) = visibleRange(total)
      reconcileVisibleSlots(start, end)
      setSpaces(slotTop(start), contentHeight - slotTop(end))
      if (!hydrating && end > start) loadVisible(start, end)
    }
  }

  /** Brings the mounted window to `[start, end)` with the fewest mounts: slots that left the window
    * are removed at either end, slots that stay keep their cell, and only the slots that entered
    * are inserted. A slot whose item was replaced at the same index gets a fresh cell, since the
    * renderer composed the previous item. Items compare by reference, not by equality: a source
    * mutation that puts an equal-but-different object at a slot is a replacement.
    */
  private def reconcileVisibleSlots(start: Int, end: Int): Unit = {
    val dropBefore = visibleSlotsProperty.iterator.takeWhile(_.index < start).length
    if (dropBefore > 0) visibleSlotsProperty.removeRange(0, dropBefore)
    val keepUntil = visibleSlotsProperty.iterator.takeWhile(_.index < end).length
    if (keepUntil < visibleSlotsProperty.size)
      visibleSlotsProperty.removeRange(keepUntil, visibleSlotsProperty.size)

    var position = 0
    (start until end).foreach { index =>
      val item = itemAt(index)
      if (position >= visibleSlotsProperty.size || visibleSlotsProperty(position).index != index)
        visibleSlotsProperty.insert(position, new VirtualListView.VisibleSlot(index, item))
      else if (!sameItem(visibleSlotsProperty(position).item, item))
        visibleSlotsProperty.update(position, new VirtualListView.VisibleSlot(index, item))
      position += 1
    }
  }

  private def sameItem(previous: Option[T], next: Option[T]): Boolean =
    (previous, next) match {
      case (Some(a), Some(b)) => a.asInstanceOf[AnyRef] eq b.asInstanceOf[AnyRef]
      case (None, None)       => true
      case _                  => false
    }

  /** Structural changes shift absolute indices, so their measurements are discarded and the cells
    * that stay mounted are remeasured. An update replaces one slot's cell, which measures itself;
    * an append shifts nothing.
    */
  override protected def handleLocalItemsChange(change: ListDataSource.Change[T]): Unit = {
    change match {
      case ListDataSource.UpdateAt(_, _, _, _) | ListDataSource.Add(_, _) => ()
      case _                                                          => resetMeasurements()
    }
    refreshItemState()
    showEndIfShorter()
  }

  /** A list that ends before the place its browser is at shows its last rows. The browser goes to the new end by itself,
    * but to where the page thought it would be, and the rows there are higher or lower than that.
    */
  private def showEndIfShorter(): Unit = {
    val last = renderableCount - 1
    if (isServed && !isPaging && last >= 0 && scrollTopProperty.get > geometry.topForIndex(last)) scrollTo(last)
  }

  override protected def resetMeasurements(): Unit = {
    geometry.clear()
    tailPaddingItems = defaultTailPadding
    scheduleMountedCellMeasure()
  }

  /** Distance of slot `index` from the top of the items surface. In a paged window the surface
    * starts at the page, not at item 0.
    */
  private def slotTop(index: Int): Double = {
    geometry.rebuildPrefixIfDirty()
    if (pagedVisibleRange) geometry.offsetFor(index) - geometry.offsetFor(pageStart)
    else geometry.offsetFor(index)
  }

  private[virtuallist] def slotTopProperty(index: Int): ReadOnlyProperty[String] =
    itemStateRevisionProperty.map(_ => Css.px(slotTop(index)))

  /** A cell reserves the estimate, never its own measurement: a measured minimum would keep a cell
    * from shrinking again, since the resize that should report the smaller height could not happen.
    */
  private[virtuallist] def slotMinHeightProperty: ReadOnlyProperty[String] =
    estimateHeightProperty.map(_ => Css.px(estimateHeight))

  override private[control] def mountedRow(index: Int): Option[ElementComponent] = mountedCells.get(index)
  override private[control] def showRow(row: HostElement): Unit                    = viewportHost.foreach(_.scrollTopTo(row))

  private[virtuallist] def registerCell(cell: VirtualListCell[T]): Unit = {
    val index = cell.index
    mountedCells.update(index, cell)
    rowMounted(index, cell)
    cell.own(Subscription.onClose {
      if (mountedCells.get(index).contains(cell)) mountedCells.remove(index)
    })
  }

  /** Cells that stay mounted across a reset still know their height; the geometry has forgotten it.
    * One frame later they are read back in one batch, so one bump repositions everything.
    */
  private def scheduleMountedCellMeasure(): Unit =
    if (isServed)
      remeasureServed(applyMeasurements(mountedCells.toVector.flatMap((index, cell) => cell.measuredHeight.map(index -> _))))
    else if (browserRendering && mountedCellMeasureFrame == 0) {
      mountedCellMeasureFrame = dom.window.requestAnimationFrame { _ =>
        mountedCellMeasureFrame = 0
        if (!isDisposed)
          applyMeasurements(mountedCells.toVector.flatMap { (index, cell) =>
            cell.measuredHeight.map(index -> _)
          })
      }
    }

  private[virtuallist] def handleMeasuredHeight(index: Int, height: Double): Unit =
    applyMeasurements(Vector(index -> height))

  /** Records measured heights and repositions the window once. Cells above the scroll anchor keep
    * the anchor in place by shifting the scroll position by their accumulated delta; the scroll
    * observer then recomputes the window.
    */
  private def applyMeasurements(measurements: Seq[(Int, Double)]): Unit =
    if (!isDisposed) {
      geometry.rebuildPrefixIfDirty()
      val anchorIndex =
        geometry.indexForOffset(math.max(0.0, scrollTopProperty.get - headerHeight))
      var anchorDelta = 0.0
      var changed     = false
      measurements.foreach { (index, height) =>
        if (height > 0)
          geometry.updateHeight(index, height).foreach { delta =>
            changed = true
            if (browserRendering && index < anchorIndex) anchorDelta += delta
          }
      }
      if (changed) {
        geometry.rebuildPrefixIfDirty()
        bumpItemState()
        val previous = scrollTopProperty.get
        val adjusted =
          if (math.abs(anchorDelta) > 0.5) math.max(0.0, previous + anchorDelta) else previous
        if (adjusted != previous) {
          scrollTopProperty.set(adjusted)
          domElement(viewportComponent).foreach(_.scrollTop = adjusted)
        } else recomputeVisible()
      }
    }

  private def knownItemCount: Option[Int] =
    currentRemoteItems match {
      case null   => Some(dataSource.totalLength)
      case remote => remote.totalCountProperty.get
    }

  /** Broader than the base default: while loading continues or the total count is unknown, the list
    * reserves space at the end so scrolling does not stop at a provisional end.
    */
  override protected def canStillGrow: Boolean =
    Option(currentRemoteItems).exists { remote =>
      remote.loadingProperty.get || remote.canLoadMore || remote.totalCountProperty.get.isEmpty
    }

  override protected def renderableCount: Int =
    knownItemCount.getOrElse {
      val loaded = Option(currentRemoteItems).fold(dataSource.totalLength)(_.loadedLength)
      if (canStillGrow) loaded + tailPaddingItems else loaded
    }

  private def contentHeight: Double =
    if (pagedVisibleRange) {
      val (start, end) = pageRange(displayItemCount)
      geometry.contentHeight(end) - geometry.offsetFor(start)
    } else geometry.contentHeight(renderableCount)

  private def estimateHeight: Double       = math.max(1.0, estimateHeightProperty.get)
  private def declaredHeaderHeight: Double =
    if (headerBody.nonEmpty && headerRowsProperty.get > 0)
      estimateHeight * headerRowsProperty.get
    else 0.0
  private def headerHeight: Double =
    if (headerBody.isEmpty) 0.0
    else math.max(declaredHeaderHeight, math.max(0.0, headerHeightProperty.get))
  private def defaultTailPadding: Int = math.max(1, prefetchItemsProperty.get) * 3

}

object VirtualListView {
  type Renderer[T] = (T | Null, Int) => AbstractComponent ?=> Unit

  private val defaultLimit = 50

  /** Identity of a mounted slot. Deliberately not a case class: two slots are the same only when
    * they are the same slot, so the Foreach over the window never treats a new slot as the old one.
    */
  private[control] final class VisibleSlot[T](val index: Int, val item: Option[T])

  private def emptyRenderer[T]: Renderer[T] =
    (_: T | Null, _: Int) => (_: AbstractComponent) ?=> ()

  def virtualList[T](
      source: ListDataSource[T]
  )(
      body: VirtualListView[T] ?=> Unit
  )(using AbstractComponent): VirtualListView[T] =
    DslLayer.child(new VirtualListView[T](source, body)) {}

  /** A list of Scala EE Property as the items, as 1.1.7 took its `ListProperty`. */
  def virtualList[T](
      items: ReadOnlyListProperty[T]
  )(
      body: VirtualListView[T] ?=> Unit
  )(using AbstractComponent): VirtualListView[T] =
    virtualList(ListDataSource.of(items))(body)

  def items[T](using list: VirtualListView[T]): ListDataSource[T] = list.items

  def estimateHeight(using list: VirtualListView[?]): Double = list.estimateHeightProperty.get
  def estimateHeight_=(value: Double)(using list: VirtualListView[?]): Unit =
    list.estimateHeightProperty.set(math.max(1.0, value))

  def estimateHeightPx(using list: VirtualListView[?]): Double = list.estimateHeightProperty.get
  def estimateHeightPx_=(value: Double)(using list: VirtualListView[?]): Unit =
    list.estimateHeightProperty.set(math.max(1.0, value))

  def overscanPx(using list: VirtualListView[?]): Double = list.overscanPxProperty.get
  def overscanPx_=(value: Double)(using list: VirtualListView[?]): Unit =
    list.overscanPxProperty.set(math.max(0.0, value))

  def prefetchItems(using list: VirtualListView[?]): Int = list.prefetchItemsProperty.get
  def prefetchItems_=(value: Int)(using list: VirtualListView[?]): Unit =
    list.prefetchItemsProperty.set(math.max(1, value))

  def paging(using list: VirtualListView[?]): Boolean =
    list.displayModeProperty.get == CollectionDisplayMode.Paging
  def paging_=(value: Boolean)(using list: VirtualListView[?]): Unit =
    list.configureDisplayMode(
      if (value) CollectionDisplayMode.Paging else CollectionDisplayMode.Scrolling
    )

  def scrolling(using list: VirtualListView[?]): Boolean                = !paging
  def scrolling_=(value: Boolean)(using list: VirtualListView[?]): Unit = paging_=(!value)

  def pageSize(using list: VirtualListView[?]): Int                = list.pageSizeProperty.get
  def pageSize_=(value: Int)(using list: VirtualListView[?]): Unit =
    list.pageSizeProperty.set(math.max(1, value))

  def headerRows(using list: VirtualListView[?]): Int                = list.headerRowsProperty.get
  def headerRows_=(value: Int)(using list: VirtualListView[?]): Unit =
    list.headerRowsProperty.set(math.max(0, value))

  def crawlable(using list: VirtualListView[?]): Boolean                = list.crawlableProperty.get
  def crawlable_=(value: Boolean)(using list: VirtualListView[?]): Unit =
    list.crawlableProperty.set(value)

  def crawlId(using list: VirtualListView[?]): Option[String]        = list.crawlIdProperty.get
  def crawlId_=(value: String)(using list: VirtualListView[?]): Unit =
    list.crawlIdProperty.set(Option(value))

  def cellRenderer[T](using list: VirtualListView[T]): Renderer[T]                = list.getRenderer
  def cellRenderer_=[T](value: Renderer[T])(using list: VirtualListView[T]): Unit =
    list.setRenderer(value)

  def header[T](body: AbstractComponent ?=> Unit)(using list: VirtualListView[T]): Unit =
    list.setHeader(body)
}
