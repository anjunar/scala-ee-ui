package com.anjunar.scalaee.ui.control.virtualized

import com.anjunar.scalaee.ui.control.data.ListDataSource
import com.anjunar.scalaee.ui.browser.{Engine, HostView, Rendering}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.browser.UrlScope
import com.anjunar.scalaee.ui.html.ClassDsl.classes
import com.anjunar.scalaee.ui.html.EventDsl.{on, onKey}
import com.anjunar.scalaee.ui.html.Anchor.{anchor, href}
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.html.Div
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.control.data.RemoteListDataSource
import com.anjunar.scalaee.ui.browser.UiEvent
import com.anjunar.scalaee.ui.control.{DomElements, Hosts}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.property.{Subscriptions, Subscription, ListProperty, Property}
import org.scalajs.dom

import scala.concurrent.Future
import scala.scalajs.js
import scala.concurrent.ExecutionContext
import com.anjunar.scalaee.ui.control.data.RemoteListChange
import com.anjunar.scalaee.ui.control.data.RemoteSort
import com.anjunar.scalaee.property.ReadOnlyProperty
abstract class VirtualizedCollection[T](protected val dataSource: ListDataSource[T])
    extends ElementComponent {

  val displayModeProperty: Property[CollectionDisplayMode] =
    Property(CollectionDisplayMode.Paging)
  val pageSizeProperty: Property[Int]  = Property(10)
  val pageIndexProperty: Property[Int] = Property(0)

  // --- supplied by the subclass -------------------------------------------

  protected def geometry: ItemGeometry

  /** Number of renderable items. For a remote list, this is the total number rather than the number
    * already loaded.
    */
  protected def renderableCount: Int

  /** Rebuilds the control-specific list of visible items. */
  protected def recomputeVisible(): Unit

  /** Responds to a change in a local (non-remote) list. */
  protected def handleLocalItemsChange(change: ListDataSource.Change[T]): Unit

  /** Discards cached measurements; default: nothing to do. */
  protected def resetMeasurements(): Unit = ()

  /** Can the list still grow? Controls loading more at the end. */
  protected def canStillGrow: Boolean =
    currentRemoteItems match {
      case null   => false
      case remote => remote.canLoadMore
    }

  // --- state ---------------------------------------------------------------

  val scrollTopProperty: Property[Double]      = Property(0.0)
  val viewportHeightProperty: Property[Double] = Property(400.0)
  val prefetchItemsProperty: Property[Int]     = Property(80)

  protected val itemStateRevisionProperty: Property[Int]   = Property(0)
  protected val remoteStateRevisionProperty: Property[Int] = Property(0)

  protected var itemsObserver: Subscription       = Subscription.empty
  protected var remoteItemsObserver: Subscription = Subscription.empty
  protected var viewportComponent: Div | Null   = null

  protected var viewportMeasureScheduled = false
  private var viewportMeasureFrame: Subscription = Subscription.empty

  /** Whether this control lives on once it is shown: in a browser, or on a server for one that shows it (16.8). */
  protected var browserRendering         = false
  protected var hydrating                = false
  protected var initialScrollIndex       = -1
  protected var urlPagingStatePresent    = false
  private var displayModeConfigured      = false

  /** The item list as a remote list, or null.
    */
  protected def currentRemoteItems: RemoteListDataSource[T] | Null =
    dataSource match {
      case remote: RemoteListDataSource[?] => remote.asInstanceOf[RemoteListDataSource[T]]
      case _                               => null
    }

  protected def itemAt(index: Int): Option[T] = dataSource.itemAt(index)

  /** Stable URL namespace for this control. Subclasses normally use their crawl ID. */
  protected def pagingUrlKey: String = getClass.getSimpleName.stripSuffix("$").toLowerCase

  protected def isPaging: Boolean = displayModeProperty.get == CollectionDisplayMode.Paging

  /** Records an explicit API choice so automatic browser enhancement does not override it. */
  private[control] def configureDisplayMode(mode: CollectionDisplayMode): Unit = {
    displayModeConfigured = true
    displayModeProperty.set(mode)
  }

  protected def pageSize: Int = math.max(1, pageSizeProperty.get)

  /** Absolute item offset of the current page. Every page starts at a limit boundary. */
  protected def pageStart: Int = math.max(0, pageIndexProperty.get) * pageSize

  protected def pageIndexForOffset(offset: Int): Int = math.max(0, offset) / pageSize

  protected def pageRange(total: Int): (Int, Int) = {
    val start = math.min(pageStart, math.max(0, total))
    start -> math.min(total, start + pageSize)
  }

  /** Reserves the requested page while a remote source has not published its final count yet. */
  protected def displayItemCount: Int =
    if (isPaging) {
      Option(currentRemoteItems) match {
        case Some(remote) if remote.totalCountProperty.get.isEmpty && canStillGrow =>
          math.max(renderableCount, pageStart + pageSize)
        case _ => renderableCount
      }
    } else renderableCount

  protected def pagedVisibleRange: Boolean =
    isPaging && !((!browserRendering || hydrating) && crawlWindow.nonEmpty && !urlPagingStatePresent)

  protected def layoutIndex(index: Int): Int =
    if (pagedVisibleRange) math.max(0, index - pageStart) else index

  protected def layoutCount(total: Int): Int =
    if (pagedVisibleRange) {
      val (start, end) = pageRange(total)
      math.max(0, end - start)
    } else total

  /** Reads the route URL before the first visible range is composed. */
  protected def initializeUrlState(): Unit = {
    val key             = pagingUrlKey
    val url             = UrlScope.current(using this).map(_.url)
    val requestedLimit  = url.flatMap(queryValue(_, s"$key.limit")).flatMap(parsePositiveInt)
    val requestedOffset = url.flatMap(queryValue(_, s"$key.offset")).flatMap(parseNonNegativeInt)
    val limit           = requestedLimit.getOrElse(pageSize)
    val offset          = requestedOffset.getOrElse(pageIndexProperty.get * limit)
    val mode            = url.flatMap(queryValue(_, s"$key.mode")).map(_.toLowerCase)
    urlPagingStatePresent = requestedLimit.nonEmpty || requestedOffset.nonEmpty || mode.nonEmpty

    pageSizeProperty.set(limit)
    if (requestedOffset.nonEmpty) pageIndexProperty.set(offset / limit)
    mode match {
      case Some("scroll") => configureDisplayMode(CollectionDisplayMode.Scrolling)
      case Some("page")   => configureDisplayMode(CollectionDisplayMode.Paging)
      case _              => ()
    }

    if (!isPaging && offset > 0) {
      initialScrollIndex = offset
      scrollTopProperty.set(topForIndex(offset))
    } else {
      initialScrollIndex = -1
      scrollTopProperty.set(0.0)
    }
  }

  protected def pageCount(total: Int): Int =
    if (total <= 0) 0 else (total + pageSize - 1) / pageSize

  protected def hasPreviousPage: Boolean = isPaging && pageIndexProperty.get > 0

  protected def hasNextPage: Boolean =
    if (!isPaging) false
    else
      Option(currentRemoteItems) match {
        case Some(remote) if remote.totalCountProperty.get.isEmpty => canStillGrow
        case _ => pageStart + pageSize < renderableCount
      }

  protected def pageStatusProperty: ReadOnlyProperty[String] =
    itemStateRevisionProperty.map { _ =>
      val total = pageCount(displayItemCount)
      if (total == 0) "No items"
      else s"Page ${math.min(pageIndexProperty.get + 1, total)} of $total"
    }

  protected def setPage(index: Int): Unit = {
    setPageOffset(math.max(0, index) * pageSize)
  }

  protected def setPageOffset(offset: Int): Unit = {
    configureDisplayMode(CollectionDisplayMode.Paging)
    val nextOffset = pageIndexForOffset(offset) * pageSize
    pageIndexProperty.set(pageIndexForOffset(nextOffset))
    scrollTopProperty.set(0.0)
    requestPageLoad(pageStart, pageStart + pageSize)
    recomputeVisible()
  }

  /** Enhances the SSR paging fallback to scrolling after successful hydration.
    *
    * The rendered slice and footer must remain unchanged while HydratingCursor claims them. The
    * callback therefore crosses the real hydration-completion boundary rather than relying on an
    * animation-frame timing guess. Explicit DSL/bridge choices and URL modes keep their requested
    * behavior. Client-only mounts run the same transition immediately.
    */
  protected def enableDefaultBrowserScrolling(): Unit =
    if (browserRendering && !displayModeConfigured && isPaging) {
      // Capture this while the control still exposes the exact SSR slice. A viewport measurement
      // may release the control's local `hydrating` flag before an async hydration session as a
      // whole has completed.
      val total         = displayItemCount
      // Without a server's slice to take over, the control itself has to look where the last visit ended.
      val lastOffset    = if (hydrating || urlPagingStatePresent) 0 else crawlWindow.fold(0)(_._1)
      val initialOffset = if (lastOffset > 0) lastOffset else if (total <= 0) 0 else visibleRange(total)._1
      Rendering.afterHydration {
        if (!isDisposed && !displayModeConfigured && isPaging) {
          initialScrollIndex = initialOffset
          displayModeProperty.set(CollectionDisplayMode.Scrolling)
          scheduleViewportMeasure()
        }
      }(using this)
    }

  /** The pager, rendered while the control pages and gone while it scrolls; visitors cannot switch.
    *
    * The server always renders it: paging is the SSR default, so crawlers follow the Previous/Next
    * links through every page. Hydration claims it unchanged, since the browser still pages until
    * hydration completes. Then [[enableDefaultBrowserScrolling]] switches to scrolling and the
    * footer is removed. An explicit paging choice (DSL, bridge or `<key>.mode=page`) keeps it.
    */
  protected def renderPagingFooter(
      cssPrefix: String
  )(using AbstractComponent): Unit =
    when(displayModeProperty.map(_ == CollectionDisplayMode.Paging)) {
      div {
        classes = Seq(s"$cssPrefix-footer", "ui-virtualized-footer")
        renderPagingControl("Previous", pageDelta = -1)
        div {
          classes = Seq("ui-virtualized-page-status")
          text(pageStatusProperty) {}
        }
        renderPagingControl("Next", pageDelta = 1)
      }
    }

  /** Uses the same element during SSR and the first browser render. Hydration cannot replace an SSR
    * link with a button because it claims the existing DOM tree.
    *
    * An enabled link keeps its href in the browser too: the href is what makes an anchor
    * keyboard-activatable (Enter) and what keeps it usable without JavaScript. The click handler
    * prevents the navigation and pages in place instead. Only a disabled link has no href, which is
    * what the stylesheets key on through `aria-disabled`.
    */
  private def renderPagingControl(label: String, pageDelta: Int)(using
      parent: AbstractComponent
  ): Unit =
    anchor(label) { link ?=>
      classes = Seq("ui-virtualized-page-button")
      link.setAttribute("role", "button")

      def enabled: Boolean =
        if (pageDelta < 0) hasPreviousPage else hasNextPage

      def offset: Int = pageStart + pageDelta * pageSize

      def updateState(): Unit = {
        val active = enabled
        link.setAttribute("aria-disabled", (!active).toString)
        link.setAttribute("tabindex", if (active) "0" else "-1")

        if (active) {
          pagingHref(offset) match {
            case Some(target) => link.href = target
            case None         => link.removeAttribute("href")
          }
        } else link.removeAttribute("href")
      }

      link.own(itemStateRevisionProperty.observe(_ => updateState()))

      if (browserRendering) {
        def activate(event: UiEvent): Unit = if (enabled) setPageOffset(offset)

        on("click", preventDefault = true)(activate)
        // role="button" promises Space activation; by itself a link only activates on Enter.
        onKey("Space")(activate)
      }
    }

  protected def requestPageLoad(start: Int, end: Int): Unit =
    if (browserRendering) {
      currentRemoteItems match {
        case null                                                                       => ()
        case remote if remote.errorProperty.get.nonEmpty                                => ()
        case remote if remote.supportsRangeLoading && !remote.isRangeLoaded(start, end) =>
          discardResult(remote.ensureRangeLoaded(start, end))
        case remote
            if !remote.supportsRangeLoading && end > remote.loadedLength && remote.canLoadMore =>
          discardResult(remote.loadMore())
        case _ => ()
      }
    }

  private def pagingHref(offset: Int): Option[String] =
    UrlScope.current(using this).map { scope =>
      val normalizedOffset = math.max(0, offset / pageSize) * pageSize
      val withOffset       =
        replaceQueryParameter(scope.url, s"$pagingUrlKey.offset", normalizedOffset.toString)
      val withLimit =
        replaceQueryParameter(withOffset, s"$pagingUrlKey.limit", pageSize.toString)
      removeQueryParameter(withLimit, s"$pagingUrlKey.mode")
    }

  private def queryValue(url: String, name: String): Option[String] =
    queryEntries(url).collectFirst { case (`name`, value) => value }

  private def queryEntries(url: String): Vector[(String, String)] = {
    val search = url.takeWhile(_ != '#').dropWhile(_ != '?').stripPrefix("?")
    if (search.isEmpty) Vector.empty
    else
      search
        .split("&")
        .iterator
        .filter(_.nonEmpty)
        .map { entry =>
          val parts = entry.split("=", 2)
          decode(parts.head) -> decode(parts.lift(1).getOrElse(""))
        }
        .toVector
  }

  private def parsePositiveInt(value: String): Option[Int] =
    value.toIntOption.filter(_ > 0)

  private def parseNonNegativeInt(value: String): Option[Int] =
    value.toIntOption.filter(_ >= 0)

  private def decode(value: String): String =
    try Engine.decodeUriComponent(value.replace("+", " "))
    catch case _: Throwable => value

  private def encode(value: String): String = Engine.encodeUriComponent(value)

  private def replaceQueryParameter(url: String, name: String, value: String): String =
    replaceQueryParameter(url, name, Some(value))

  private def removeQueryParameter(url: String, name: String): String =
    replaceQueryParameter(url, name, None)

  private def replaceQueryParameter(url: String, name: String, value: Option[String]): String = {
    val hash = url.indexOf('#') match {
      case -1    => ""
      case index => url.drop(index)
    }
    val withoutHash = if (hash.isEmpty) url else url.dropRight(hash.length)
    val path        = withoutHash.takeWhile(_ != '?')
    val entries     = queryEntries(withoutHash).filterNot(_._1 == name) ++ value.map(name -> _)
    val search      =
      if (entries.isEmpty) ""
      else
        entries
          .map { case (key, current) => s"${encode(key)}=${encode(current)}" }
          .mkString("?", "&", "")
    s"$path$search$hash"
  }

  protected def remoteLoading: Boolean =
    currentRemoteItems match {
      case null   => false
      case remote => remote.loadingProperty.get
    }

  protected def remoteError: Option[Throwable] =
    currentRemoteItems match {
      case null   => None
      case remote => remote.errorProperty.get
    }

  // --- revision counters ---------------------------------------------------

  protected def bumpItemState(): Unit =
    itemStateRevisionProperty.set(itemStateRevisionProperty.get + 1)

  protected def bumpRemoteState(): Unit =
    remoteStateRevisionProperty.set(remoteStateRevisionProperty.get + 1)

  protected def refreshItemState(): Unit = {
    if (itemsUpdateInProgress) return
    bumpItemState()
    recomputeVisible()
    // The position to begin at may have waited for these items.
    if (initialScrollIndex > 0 && viewportComponent != null) scheduleViewportMeasure()
  }

  protected def itemsUpdateInProgress: Boolean =
    Option(currentRemoteItems).exists(_.isUpdatingItems)

  protected def handleRemoteItemsChange(change: RemoteListChange[T]): Unit = {
    change match {
      case RemoteListChange.Reset()       => resetMeasurements()
      case RemoteListChange.Structural(_) => resetMeasurements()
      case _                              => ()
    }
    bumpRemoteState()
    refreshItemState()
  }

  // --- observers -----------------------------------------------------------

  /** Attaches observers to the data source supplied at construction. [[onRemoteSortingChanged]] is
    * the hook for CrawlableCollection.
    */
  protected def wireItemsObserver(): Unit = {
    itemsObserver.close()
    remoteItemsObserver.close()
    bumpRemoteState()

    val remote = currentRemoteItems

    itemsObserver =
      if (remote == null) dataSource.observeChanges(handleLocalItemsChange)
      else remote.observeIndexedChanges(handleRemoteItemsChange)

    currentRemoteItems match {
      case null   => remoteItemsObserver = Subscription.empty
      case remote =>
        val composite = new Subscriptions()

        composite += (remote.loadingProperty.observe { _ =>
          bumpRemoteState()
          refreshItemState()
        })
        composite += (remote.errorProperty.observe { _ =>
          bumpRemoteState()
          refreshItemState()
        })
        composite += (remote.totalCountProperty.observe(_ => refreshItemState()))
        composite += (remote.hasMoreProperty.observe(_ => refreshItemState()))
        composite += (remote.sortingProperty.onChange { (_, sorting) =>
          resetMeasurements()
          refreshItemState()
          onRemoteSortingChanged(sorting)
        })

        remoteItemsObserver = composite

        // A known empty result is already loaded. Only bootstrap sources that may still have
        // items; otherwise mounting a preloaded empty page repeats the route's request.
        if (
          browserRendering && remote.loadedLength == 0 &&
          !remote.totalCountProperty.get.contains(0) &&
          !remote.loadingProperty.get && remote.errorProperty.get.isEmpty
        ) discardResult(remote.reload())
    }

    resetMeasurements()
    refreshItemState()
  }

  /** Hook for CrawlableCollection; nothing to do without crawl state. */
  protected def onRemoteSortingChanged(
      sorting: Vector[RemoteSort]
  ): Unit = ()

  // --- scrolling and measurement ------------------------------------------

  /** Takes over how far the viewport is scrolled, and its size. */
  private[control] def readScrollState(): Unit =
    viewOf(viewportComponent).foreach { viewport =>
      scrollTopProperty.set(viewport.scrollTop)
      onScrollLeftChanged(viewport.scrollLeft)
      applyViewportSize(viewport.clientWidth, viewport.clientHeight)
    }

  /** [[readScrollState]] for an element of this browser. */
  protected def updateScrollState(element: dom.html.Element): Unit = {
    scrollTopProperty.set(element.scrollTop)
    onScrollLeftChanged(element.scrollLeft)
    updateViewportSize(element)
  }

  /** Hook for horizontally scrolling controls; only TableView needs it. */
  protected def onScrollLeftChanged(scrollLeft: Double): Unit = ()

  protected def updateViewportSize(element: dom.html.Element): Unit =
    applyViewportSize(element.clientWidth.toDouble, element.clientHeight.toDouble)

  /** Applies a measured viewport size.
    *
    * Separated from [[updateViewportSize]] so applying it is testable without a DOM. The protected
    * bug was here: the base initially applied only height because it came from VirtualListView.
    * TableView and DataGrid also need width; without it both remained at their initial 800, the
    * grid showed one column too few, and the table distributed widths over too narrow a surface.
    */
  private[control] def applyViewportSize(width: Double, height: Double): Unit = {
    if (width > 0) onViewportWidthMeasured(width)
    if (height > 0) viewportHeightProperty.set(height)
  }

  /** Hook for controls with horizontal extent. VirtualListView is single-column and needs no width.
    */
  protected def onViewportWidthMeasured(width: Double): Unit = ()

  protected def scheduleViewportMeasure(): Unit =
    if (!viewportMeasureScheduled && browserRendering) {
      viewportMeasureScheduled = true
      viewportMeasureFrame = onFrame {
        runScheduledViewportMeasure {
          viewOf(viewportComponent).foreach(viewport => measureViewport(viewport.clientWidth, viewport.clientHeight))
        }
      }
    }

  private[control] def runScheduledViewportMeasure(measure: => Unit): Unit = {
    viewportMeasureScheduled = false
    viewportMeasureFrame = Subscription.empty
    if (!isDisposed) measure
  }

  /** Body of a viewport measurement: apply size, then notify follow-ups.
    *
    * Separated from requestAnimationFrame so the chain is testable without a DOM. A bug lived here:
    * consolidation in P3-1 lost the second step, so saved scroll position was never restored and
    * hydrating remained true permanently, which in turn blocked loading more.
    */
  private[control] def measureViewport(width: Double, height: Double): Unit = {
    applyViewportSize(width, height)
    onViewportMeasured()
  }

  /** Hook after a viewport measurement. CrawlableCollection uses it to restore saved scroll
    * position and release hydration.
    */
  protected def onViewportMeasured(): Unit = ()

  /** Attaches item observers and ensures they are removed when the component is disposed. Called by
    * the subclass's installObservers.
    */
  protected def installItemObservers(): Unit = {
    own(Subscription.onClose {
      itemsObserver.close()
      remoteItemsObserver.close()
    })
    wireItemsObserver()
  }

  /** Observes the viewport size.
    *
    * This appeared identically in afterCompose of all three controls: a ResizeObserver on the
    * viewport plus a window resize listener, both targeting scheduleViewportMeasure.
    */
  protected def observeViewportSize(): Unit = {
    own(Subscription.onClose {
      viewportMeasureFrame.close()
      viewportMeasureFrame = Subscription.empty
      viewportMeasureScheduled = false
    })

    Hosts.element(viewportComponent).foreach(viewport => own(viewport.onResize(() => scheduleViewportMeasure())))

    if (Rendering.isBrowser(using this)) {
      // A js.Function1, not a Scala function: the implicit conversion would allocate a new JS
      // closure per use, and removeEventListener would then never see the one that was added.
      val listener: js.Function1[dom.Event, Unit] = _ => scheduleViewportMeasure()
      dom.window.addEventListener("resize", listener)
      own(Subscription.onClose(dom.window.removeEventListener("resize", listener)))
    }
  }

  /** Continuously measures a header element's height and writes it to `target`. The three controls
    * differ only in which element and property they provide.
    */
  protected def observeHeaderHeight(
      header: AbstractComponent | Null,
      target: Property[Double]
  ): Unit =
    for (element <- Hosts.element(header); view <- element.view) {
      val measure = () => {
        val value = math.max(0.0, view.offsetHeight)
        if (math.abs(target.get - value) > 0.5) target.set(value)
      }
      own(element.onFrame(measure))
      own(element.onResize(measure))
    }

  /** What `component` measures, in this browser or in the one that shows a page of this server. */
  private[control] def viewOf(component: AbstractComponent | Null): Option[HostView] = Hosts.view(component)

  /** Runs `task` with the next picture. */
  private[control] def onFrame(task: => Unit): Subscription = host.onFrame(() => task)

  protected def domElement(component: AbstractComponent | Null): Option[dom.html.Element] =
    DomElements.htmlElement(component)

  protected def topForIndex(index: Int): Double =
    geometry.topForIndex(index)

  /** Visible range as `[start, end)`.
    *
    * The first branch is identical in all three controls: during server rendering and hydration,
    * crawl state determines the slice rather than scroll position, otherwise the rendered slice
    * would not be reproducible. Only the else branch differs and belongs to geometry.
    */
  protected def visibleRange(total: Int): (Int, Int) =
    if ((!browserRendering || hydrating) && crawlWindow.nonEmpty && !urlPagingStatePresent) {
      val (offset, limit) = crawlWindow.get
      val start           = math.min(offset, total)
      (start, math.min(total, start + limit))
    } else if (isPaging) {
      pageRange(total)
    } else {
      // Items of a page on a server are a round trip away. So what comes next is there before it is scrolled to: one more
      // viewport on either side.
      val height = viewportHeightProperty.get
      val ahead  = if (Rendering.isRemote(using this)) height else 0.0
      val above  = math.min(ahead, math.max(0.0, scrollTopProperty.get))
      geometry.visibleRange(total, scrollTopProperty.get - above, above + height + ahead)
    }

  /** Slice to show during server rendering, or None. CrawlableCollection overrides this.
    */
  protected def crawlWindow: Option[(Int, Int)] = None

  // --- loading more --------------------------------------------------------

  /** Runs prefetching for the visible range.
    *
    * This version comes from DataGrid and VirtualListView; TableView had an older one without a
    * prefetch window or page alignment and inherits the improvement here. See VIRTUALIZATION.md.
    */
  protected def requestLazyLoadIfNecessary(start: Int, end: Int): Unit =
    currentRemoteItems match {
      case null                                        => ()
      case remote if remote.errorProperty.get.nonEmpty => ()
      case remote if remote.supportsRangeLoading       =>
        val prefetch    = math.max(1, prefetchItemsProperty.get)
        val total       = renderableCount
        val requestFrom = math.max(0, start - prefetch)
        val requestTo   = math.min(total, end + prefetch)
        val pageSize    = math.max(prefetch, math.max(1, end - start))
        val pageFrom    = requestFrom / pageSize * pageSize
        val pageTo      = math.min(
          total,
          math.max(pageFrom + 1, ((requestTo + pageSize - 1) / pageSize) * pageSize)
        )
        // Deduplication belongs to RemoteListProperty: identical requests share a Future there. The
        // control need not keep bookkeeping for them.
        if (pageTo > pageFrom && !remote.isRangeLoaded(pageFrom, pageTo)) {
          discardResult(remote.ensureRangeLoaded(pageFrom, pageTo))
        }
      case remote if canStillGrow =>
        val threshold = math.max(1, prefetchItemsProperty.get / 2)
        if (remote.loadedLength == 0) discardResult(remote.reload())
        else if (end >= math.max(0, remote.loadedLength - threshold))
          discardResult(remote.loadMore())
      case _ => ()
    }

  /** A loading Future whose result the control does not need. recover prevents an unhandled
    * failure; the error itself lives in RemoteListProperty.errorProperty and is rendered from
    * there.
    */
  protected def discardResult(result: Future[?]): Unit = {
    result.recover { case _ => () }(using ExecutionContext.parasitic)
    ()
  }
}
