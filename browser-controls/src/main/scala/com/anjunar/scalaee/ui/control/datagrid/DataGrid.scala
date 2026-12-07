package com.anjunar.scalaee.ui.control.datagrid

import com.anjunar.scalaee.ui.control.data.ListDataSource
import com.anjunar.scalaee.ui.browser.Rendering
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.virtualized.{CollectionDisplayMode, CrawlableCollection, GridGeometry, VirtualizedCollection}
import com.anjunar.scalaee.ui.control.datagrid.DataGrid
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.control.data.RemoteSort
import com.anjunar.scalaee.ui.html.ClassDsl.{addClass, classIf, classes}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.EventDsl.{on, onClick}
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.html.Div
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.*
import com.anjunar.scalaee.ui.statement.foreach
import org.scalajs.dom

import scala.collection.mutable
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*

final class DataGrid[T] private (
    source: ListDataSource[T],
    configure: DataGrid[T] ?=> Unit
) extends VirtualizedCollection[T](source),
      CrawlableCollection[T] {

  override val tagName: String = "div"

  val itemWidthProperty: Property[Double]     = Property(320.0)
  val itemHeightProperty: Property[Double]    = Property(220.0)
  val gapProperty: Property[Double]           = Property(16.0)
  val overscanRowsProperty: Property[Int]     = Property(2)
  val viewportWidthProperty: Property[Double] = Property(800.0)
  val headerRowsProperty: Property[Int]       = Property(0)

  prefetchItemsProperty.set(40)

  /** The mounted window as absolute slots carrying only index and item. A cell's position is not
    * part of its slot: the cell binds it to [[itemStateRevisionProperty]], so a viewport resize or
    * a gap change moves the cells instead of remounting the whole window.
    */
  private val visibleCellsProperty = ListProperty[DataGrid.VisibleCell[T]]()
  private val headerHeightProperty = Property(0.0)

  /** Fixed cell size in a grid with N columns. This is all that distinguishes DataGrid from
    * TableView and VirtualListView.
    */
  override protected val geometry: GridGeometry =
    new GridGeometry(
      columnCount = () => columnCount,
      itemHeight = () => itemHeight,
      gap = () => gap,
      contentTopOffset = () => contentTopOffset,
      overscanRows = () => overscanRowsProperty.get
    )

  /** The column count depends on the measured width. */
  override protected def onViewportWidthMeasured(width: Double): Unit =
    viewportWidthProperty.set(width)

  override protected def crawlControlName: String = "DataGrid"
  override protected def crawlDefaultLimit: Int   = DataGrid.defaultLimit
  override protected def pagingUrlKey: String     = crawlIdProperty.get.getOrElse("grid")

  private var cellRendererBody: Option[DataGrid.Renderer[T]]                        = None
  private var toolbarBody: Option[AbstractComponent ?=> Unit]            = None
  private var headerBody: Option[AbstractComponent ?=> Unit]             = None
  private var loadingPlaceholderBody: Option[AbstractComponent ?=> Unit] = None
  private var emptyPlaceholderBody: Option[AbstractComponent ?=> Unit]   = None
  private var headerComponent: Div | Null                                           = null

  def items: ListDataSource[T] = dataSource

  def setRenderer(renderer: DataGrid.Renderer[T]): Unit = {
    cellRendererBody = Option(renderer)
    // Mounted cells composed the previous renderer; only a remount picks up the new one.
    visibleCellsProperty.clear()
    refreshItemState()
  }

  def getRenderer: DataGrid.Renderer[T] =
    cellRendererBody.getOrElse(DataGrid.emptyRenderer[T])

  private[control] def setHeader(body: AbstractComponent ?=> Unit): Unit =
    headerBody = Some(body)

  private[control] def setToolbar(body: AbstractComponent ?=> Unit): Unit =
    toolbarBody = Some(body)

  private[control] def setLoadingPlaceholder(
      body: AbstractComponent ?=> Unit
  ): Unit =
    loadingPlaceholderBody = Some(body)

  private[control] def setEmptyPlaceholder(
      body: AbstractComponent ?=> Unit
  ): Unit =
    emptyPlaceholderBody = Some(body)

  def refresh(): Unit = refreshItemState()

  def scrollTo(index: Int): Unit = {
    val total = renderableCount
    if (total > 0) {
      val clamped       = math.max(0, math.min(total - 1, index))
      val nextScrollTop = topForIndex(clamped)
      scrollTopProperty.set(nextScrollTop)
      domElement(viewportComponent).foreach(_.scrollTop = nextScrollTop)
    }
  }

  override def compose(): Unit = {
    browserRendering = Rendering.isBrowser(using this)
    hydrating = Rendering.isHydrating(using this)

    // Configuration is structural: renderer and slots must exist before any
    // dynamic mount point is created so SSR and hydration see the same tree.
    configure(using this)
    initializeCrawlState()
    initializeUrlState()
    installObservers()

    if (browserRendering && !isPaging) {
      val (offset, _) = crawlParams
      if (offset > 0) {
        initialScrollIndex = offset
        if (!hydrating) scrollTopProperty.set(topForIndex(offset))
      }
    }

    DslLayer.render(this) {
      addClass("ui-data-grid")
      resolvedCrawlId.foreach(setAttribute("id", _))
      classIf("ui-data-grid-loading", remoteStateRevisionProperty.map(_ => remoteLoading))
      classIf("ui-data-grid-error", remoteStateRevisionProperty.map(_ => remoteError.nonEmpty))

      style {
        display = "flex"
        flexDirection = "column"
        width = "100%"
        height = "100%"
        overflow = "hidden"
        position = "relative"
      }

      toolbarBody.foreach { body =>
        div {
          classes = Seq("ui-data-grid-toolbar-slot")
          body
        }
      }

      viewportComponent = div {
        classes = Seq("ui-data-grid-viewport")
        style {
          width = "100%"
          flex = "1 1 auto"
          minHeight = "0"
          // A paging window can contain more card rows than the host happens to be high. Those
          // rows must remain reachable; virtualization is disabled for the page slice anyway.
          overflow = "auto"
          position = "relative"
        }

        on("scroll") { event =>
          event.raw match {
            case raw: dom.Event =>
              raw.currentTarget match {
                case target: dom.html.Element => updateScrollState(target)
                case _                        => ()
              }
            case _ => ()
          }
        }

        div { contentComponent ?=>
          classes = Seq("ui-data-grid-content")
          style {
            width = itemStateRevisionProperty.map(_ => px(contentWidth))
            minWidth = "100%"
            padding = px(gap)
            boxSizing = "border-box"
          }
          contentComponent.own(
            gapProperty.observe(value =>
              contentComponent.setStyle("padding", px(math.max(0.0, value)))
            )
          )

          headerBody.foreach { body =>
            headerComponent = div { currentHeader ?=>
              classes = Seq("ui-data-grid-header-slot")
              style {
                display = itemStateRevisionProperty.map(_ => if (headerVisible) "block" else "none")
                width = "100%"
                minHeight = itemStateRevisionProperty.map(_ => px(declaredHeaderHeight))
                boxSizing = "border-box"
                marginBottom =
                  itemStateRevisionProperty.map(_ => px(if (headerVisible) gap else 0.0))
              }
              currentHeader.own(
                gapProperty.observe(value =>
                  currentHeader.setStyle(
                    "margin-bottom",
                    px(if (headerVisible) math.max(0.0, value) else 0.0)
                  )
                )
              )
              body
            }
          }

          div {
            classes = Seq("ui-data-grid-items-surface")
            style {
              position = "relative"
              width = itemStateRevisionProperty.map(_ => px(surfaceWidth))
              minWidth = "100%"
              height = itemStateRevisionProperty.map(_ => px(contentHeight))
            }

            foreach(visibleCellsProperty) { cell =>
              DataGrid.dataGridCell(this, cell)
            }
          }
        }

        when(itemStateRevisionProperty.map(_ => renderableCount == 0)) {
          div {
            classes = Seq("ui-data-grid-placeholder")
            style {
              display = "flex"
              top = itemStateRevisionProperty.map(_ => px(headerHeight))
            }

            when(remoteStateRevisionProperty.map(_ => remoteLoading)) {
              loadingPlaceholderBody match {
                case Some(body) =>
                  body
                case None =>
                  div {
                    classes = Seq("ui-data-grid-default-placeholder")
                    text("Loading grid data...") {}
                  }
              }
            }

            when(remoteStateRevisionProperty.map(_ => !remoteLoading && remoteError.nonEmpty)) {
              div {
                classes = Seq("ui-data-grid-default-placeholder")
                text(placeholderTextProperty) {}
              }
            }

            when(remoteStateRevisionProperty.map(_ => !remoteLoading && remoteError.isEmpty)) {
              emptyPlaceholderBody match {
                case Some(body) =>
                  body
                case None =>
                  div {
                    classes = Seq("ui-data-grid-default-placeholder")
                    text("No content in grid") {}
                  }
              }
            }
          }
        }

      }

      renderPagingFooter("ui-data-grid")
    }
  }

  override def afterCompose(): Unit =
    if (browserRendering) {
      initializeBrowserCrawlState()
      enableDefaultBrowserScrolling()
      scheduleViewportMeasure()
      observeHeaderHeight(headerComponent, headerHeightProperty)
      observeViewportSize()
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
    own(viewportWidthProperty.onChange((_, _) => refreshItemState()))
    own(viewportHeightProperty.onChange((_, _) => recomputeVisible()))
    own(itemWidthProperty.onChange((_, _) => refreshItemState()))
    own(itemHeightProperty.onChange((_, _) => refreshItemState()))
    own(gapProperty.onChange((_, _) => refreshItemState()))
    own(headerRowsProperty.onChange((_, _) => refreshItemState()))
    own(overscanRowsProperty.onChange((_, _) => recomputeVisible()))
    own(prefetchItemsProperty.onChange((_, _) => recomputeVisible()))
    own(crawlableProperty.onChange((_, _) => refreshConfiguredCrawlState()))
    own(crawlIdProperty.onChange((_, _) => refreshConfiguredCrawlState()))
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
    val total = displayItemCount
    if (total <= 0) visibleCellsProperty.clear()
    else {
      val (start, end) = visibleRange(total)
      reconcileVisibleCells(start, end)
      // Also while hydrating: a saved crawl window may lie beyond what the client source holds, and
      // its cells are already on screen from the server. Waiting for the first viewport measurement
      // would leave them without data for a frame -- or for good where nothing measures.
      if (browserRendering && end > start) {
        if (isPaging) requestPageLoad(start, end)
        else requestLazyLoadIfNecessary(start, end)
      }
    }
  }

  /** Brings the mounted window to `[start, end)` with the fewest mounts: slots that left the window
    * are removed at either end, slots that stay keep their cell, and only the slots that entered
    * are inserted. A slot whose item was replaced at the same index gets a fresh cell, since the
    * renderer composed the previous item. Items compare by reference, not by equality: a source
    * mutation that puts an equal-but-different object at a slot is a replacement.
    */
  private def reconcileVisibleCells(start: Int, end: Int): Unit = {
    val dropBefore = visibleCellsProperty.iterator.takeWhile(_.index < start).length
    if (dropBefore > 0) visibleCellsProperty.removeRange(0, dropBefore)
    val keepUntil = visibleCellsProperty.iterator.takeWhile(_.index < end).length
    if (keepUntil < visibleCellsProperty.size)
      visibleCellsProperty.removeRange(keepUntil, visibleCellsProperty.size)

    var position = 0
    (start until end).foreach { index =>
      val item = itemAt(index)
      if (position >= visibleCellsProperty.size || visibleCellsProperty(position).index != index)
        visibleCellsProperty.insert(position, new DataGrid.VisibleCell(index, item))
      else if (!sameItem(visibleCellsProperty(position).item, item))
        visibleCellsProperty.update(position, new DataGrid.VisibleCell(index, item))
      position += 1
    }
  }

  private def sameItem(previous: Option[T], next: Option[T]): Boolean =
    (previous, next) match {
      case (Some(a), Some(b)) => a.asInstanceOf[AnyRef] eq b.asInstanceOf[AnyRef]
      case (None, None)       => true
      case _                  => false
    }

  private def cellTop(index: Int): Double  = layoutIndex(index) / columnCount * rowStep
  private def cellLeft(index: Int): Double =
    outerGap + layoutIndex(index) % columnCount * columnStep

  private def cellTopProperty(index: Int): ReadOnlyProperty[String] =
    itemStateRevisionProperty.map(_ => px(cellTop(index)))
  private def cellLeftProperty(index: Int): ReadOnlyProperty[String] =
    itemStateRevisionProperty.map(_ => px(cellLeft(index)))
  private def cellWidthProperty: ReadOnlyProperty[String] =
    itemStateRevisionProperty.map(_ => px(renderedItemWidth))
  private def cellHeightProperty: ReadOnlyProperty[String] =
    itemStateRevisionProperty.map(_ => px(itemHeight))

  private def placeholderTextProperty: ReadOnlyProperty[String] =
    remoteStateRevisionProperty.map { _ =>
      remoteError
        .flatMap(error => Option(error.getMessage))
        .filter(_.nonEmpty)
        .getOrElse(if (remoteError.nonEmpty) "Could not load grid data" else "No content in grid")
    }

  private def columnCount: Int = columnsFor(viewportWidthProperty.get)

  private def columnsFor(width: Double): Int = {
    val available = math.max(1.0, math.max(1.0, width) - gap)
    math.max(1, math.floor(available / preferredColumnStep).toInt)
  }

  private def contentWidth: Double = {
    val columns = columnCount
    columns * renderedItemWidth + math.max(0, columns + 1) * gap
  }

  private def surfaceWidth: Double = {
    val columns = columnCount
    columns * renderedItemWidth + math.max(0, columns - 1) * gap
  }

  private def contentHeight: Double =
    geometry.contentHeight(layoutCount(displayItemCount))

  override protected def renderableCount: Int = math.max(0, dataSource.totalLength)

  /** DataGrid recomputes on every change -- each cell's grid position can shift whenever the count
    * changes.
    */
  override protected def handleLocalItemsChange(change: ListDataSource.Change[T]): Unit =
    refreshItemState()

  private def renderedItemWidth: Double = {
    val columns   = math.max(1, columnCount)
    val available = math.max(1.0, viewportWidthProperty.get - (columns + 1) * gap)
    math.max(1.0, available / columns)
  }

  private def itemWidth: Double            = math.max(1.0, itemWidthProperty.get)
  private def itemHeight: Double           = math.max(1.0, itemHeightProperty.get)
  private def gap: Double                  = math.max(0.0, gapProperty.get)
  private def outerGap: Double             = gap
  private def columnStep: Double           = renderedItemWidth + gap
  private def preferredColumnStep: Double  = itemWidth + gap
  private def rowStep: Double              = itemHeight + gap
  private def declaredHeaderHeight: Double =
    if (headerVisible && headerRowsProperty.get > 0)
      headerRowsProperty.get * itemHeight + math.max(0, headerRowsProperty.get - 1) * gap
    else 0.0
  private def headerHeight: Double =
    if (!headerVisible) 0.0
    else math.max(declaredHeaderHeight, math.max(0.0, headerHeightProperty.get))
  private def headerVisible: Boolean =
    headerBody.nonEmpty && (!isPaging || pageStart == 0)
  private def contentTopOffset: Double =
    outerGap + headerHeight + (if (headerHeight > 0.5) gap else 0.0)

  private def px(value: Double): String = s"${value}px"
}

object DataGrid {
  type Renderer[T] = (T | Null, Int) => AbstractComponent ?=> Unit

  private val defaultLimit = 50

  private def emptyRenderer[T]: Renderer[T] =
    (_: T | Null, _: Int) => (_: AbstractComponent) ?=> ()

  /** Identity of a mounted slot. Deliberately not a case class: two slots are the same only when
    * they are the same slot, so the Foreach over the window never treats a new slot as the old one.
    */
  private[control] final class VisibleCell[T](val index: Int, val item: Option[T])

  def dataGrid[T](
      source: ListDataSource[T]
  )(
      body: DataGrid[T] ?=> Unit
  )(using AbstractComponent): DataGrid[T] =
    DslLayer.child(new DataGrid[T](source, body)) {}

  /** A list of Scala EE Property as the items, as 1.1.7 took its `ListProperty`. */
  def dataGrid[T](
      items: ReadOnlyListProperty[T]
  )(
      body: DataGrid[T] ?=> Unit
  )(using AbstractComponent): DataGrid[T] =
    dataGrid(ListDataSource.of(items))(body)

  def items[T](using grid: DataGrid[T]): ListDataSource[T] = grid.items

  def itemWidthPx(using grid: DataGrid[?]): Double                = grid.itemWidthProperty.get
  def itemWidthPx_=(value: Double)(using grid: DataGrid[?]): Unit =
    grid.itemWidthProperty.set(value)

  def itemHeightPx(using grid: DataGrid[?]): Double                = grid.itemHeightProperty.get
  def itemHeightPx_=(value: Double)(using grid: DataGrid[?]): Unit =
    grid.itemHeightProperty.set(value)

  def gapPx(using grid: DataGrid[?]): Double                = grid.gapProperty.get
  def gapPx_=(value: Double)(using grid: DataGrid[?]): Unit = grid.gapProperty.set(value)

  def headerRows(using grid: DataGrid[?]): Int                = grid.headerRowsProperty.get
  def headerRows_=(value: Int)(using grid: DataGrid[?]): Unit =
    grid.headerRowsProperty.set(math.max(0, value))

  def overscanRows(using grid: DataGrid[?]): Int                = grid.overscanRowsProperty.get
  def overscanRows_=(value: Int)(using grid: DataGrid[?]): Unit =
    grid.overscanRowsProperty.set(math.max(0, value))

  def prefetchItems(using grid: DataGrid[?]): Int                = grid.prefetchItemsProperty.get
  def prefetchItems_=(value: Int)(using grid: DataGrid[?]): Unit =
    grid.prefetchItemsProperty.set(math.max(1, value))

  def paging(using grid: DataGrid[?]): Boolean =
    grid.displayModeProperty.get == CollectionDisplayMode.Paging
  def paging_=(value: Boolean)(using grid: DataGrid[?]): Unit =
    grid.configureDisplayMode(
      if (value) CollectionDisplayMode.Paging else CollectionDisplayMode.Scrolling
    )

  def scrolling(using grid: DataGrid[?]): Boolean                = !paging
  def scrolling_=(value: Boolean)(using grid: DataGrid[?]): Unit = paging_=(!value)

  def pageSize(using grid: DataGrid[?]): Int                = grid.pageSizeProperty.get
  def pageSize_=(value: Int)(using grid: DataGrid[?]): Unit =
    grid.pageSizeProperty.set(math.max(1, value))

  def crawlable(using grid: DataGrid[?]): Boolean                = grid.crawlableProperty.get
  def crawlable_=(value: Boolean)(using grid: DataGrid[?]): Unit = grid.crawlableProperty.set(value)

  def crawlId(using grid: DataGrid[?]): Option[String]        = grid.crawlIdProperty.get
  def crawlId_=(value: String)(using grid: DataGrid[?]): Unit =
    grid.crawlIdProperty.set(Option(value))

  def cellRenderer[T](using grid: DataGrid[T]): Renderer[T]                = grid.getRenderer
  def cellRenderer_=[T](value: Renderer[T])(using grid: DataGrid[T]): Unit = grid.setRenderer(value)

  def header[T](body: AbstractComponent ?=> Unit)(using grid: DataGrid[T]): Unit =
    grid.setHeader(body)

  def toolbar[T](body: AbstractComponent ?=> Unit)(using grid: DataGrid[T]): Unit =
    grid.setToolbar(body)

  def loadingPlaceholder[T](body: AbstractComponent ?=> Unit)(using
      grid: DataGrid[T]
  ): Unit =
    grid.setLoadingPlaceholder(body)

  def emptyPlaceholder[T](body: AbstractComponent ?=> Unit)(using
      grid: DataGrid[T]
  ): Unit =
    grid.setEmptyPlaceholder(body)

  private def dataGridCell[T](
      grid: DataGrid[T],
      cell: VisibleCell[T]
  )(using AbstractComponent): DataGridCell[T] =
    DslLayer.child(new DataGridCell(grid, cell)) {}

  /** One mounted slot. The cell owns its item and index for its whole life; its position is the
    * grid's and follows the geometry revision, so a resize moves the cell without recomposing it.
    */
  private final class DataGridCell[T](
      grid: DataGrid[T],
      cell: VisibleCell[T]
  ) extends ElementComponent {
    override val tagName: String = "div"

    override def compose(): Unit =
      DslLayer.render(this) {
        addClass("ui-data-grid-cell")
        if (cell.item.isEmpty) addClass("ui-data-grid-cell-loading")
        style {
          position = "absolute"
          left = grid.cellLeftProperty(cell.index)
          top = grid.cellTopProperty(cell.index)
          width = grid.cellWidthProperty
          height = grid.cellHeightProperty
          boxSizing = "border-box"
        }

        val value: T | Null = cell.item match {
          case Some(item) => item
          case None       => null
        }
        grid.cellRendererBody.foreach { renderCell => renderCell(value, cell.index) }
      }
  }
}
