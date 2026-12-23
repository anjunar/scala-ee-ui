package com.anjunar.scalaee.ui.control.virtualized

import com.anjunar.scalaee.ui.control.data.ListDataSource
import com.anjunar.scalaee.ui.browser.{Css, Engine, HostElement, Rendering, UiEvent, Watch}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.browser.UrlScope
import com.anjunar.scalaee.ui.html.ClassDsl.classes
import com.anjunar.scalaee.ui.html.StyleDsl.{css, style}
import com.anjunar.scalaee.ui.html.EventDsl.on
import com.anjunar.scalaee.ui.html.Anchor.{anchor, href}
import com.anjunar.scalaee.ui.statement.when
import com.anjunar.scalaee.ui.html.Div
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.control.data.RemoteListDataSource
import com.anjunar.scalaee.ui.browser.{EventRule, Keys}
import com.anjunar.scalaee.ui.control.DomElements
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.property.{Subscriptions, Subscription, ListProperty, Property}
import org.scalajs.dom

import scala.collection.mutable
import scala.concurrent.Future
import scala.scalajs.js
import scala.concurrent.ExecutionContext
import com.anjunar.scalaee.ui.control.data.RemoteListChange
import com.anjunar.scalaee.ui.control.data.RemoteSort
import com.anjunar.scalaee.property.{ReadOnlyProperty, computed}
import com.anjunar.scalaee.ui.i18n.{LocaleFallback, RuntimeMessage}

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
  private var viewportMeasureFrame       = 0
  protected var browserRendering         = false

  protected var hydrating                = false
  protected var initialScrollIndex       = -1
  protected var urlPagingStatePresent    = false
  private var displayModeConfigured      = false

  /** Whether its pages are turned and loaded: in a browser, and on a server for a page that a browser shows. */
  protected def live: Boolean = browserRendering || Rendering.isLive(using this)

  /** Whether the page runs on a server while a browser shows it, which tells the page how large everything is and how far
    * it is scrolled, and scrolls when the page wants it to (ARCHITECTURE 16.7). Asked from `compose` on.
    */
  private[control] final lazy val isServed: Boolean = !browserRendering && Rendering.isLive(using this)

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
    isPaging && !showsCrawlWindow

  /** Whether the crawl state decides the rows, which then do not move: in a server render, and while a browser claims
    * its nodes. A page on a server that a browser shows turns its pages.
    */
  private def showsCrawlWindow: Boolean =
    (!live || hydrating) && crawlWindow.nonEmpty && !urlPagingStatePresent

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
      // As in a browser, which begins with a page only because the server's render has one.
      case _ => if (isServed && !displayModeConfigured) displayModeProperty.set(CollectionDisplayMode.Scrolling)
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

  protected def pageStatusProperty: ReadOnlyProperty[String] = {
    val runtime = environment.i18n
    computed {
      val _       = itemStateRevisionProperty()
      val total   = pageCount(displayItemCount)
      val message =
        if (total == 0) PagingTexts.empty
        else PagingTexts.page(math.min(pageIndexProperty.get + 1, total), total)
      runtime.resolver.resolve(message, LocaleFallback(runtime.trackedLocale))
    }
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
    *
    * In a page that runs on a server nothing has to be claimed, and there is no pager where there is but one page.
    */
  protected def renderPagingFooter(
      cssPrefix: String
  )(using AbstractComponent): Unit =
    when(
      if (isServed) itemStateRevisionProperty.map(_ => hasPreviousPage || hasNextPage)
      else displayModeProperty.map(_ == CollectionDisplayMode.Paging)
    ) {
      div {
        classes = Seq(s"$cssPrefix-footer", "ui-virtualized-footer")
        renderPagingControl(PagingTexts.previous, pageDelta = -1)
        div {
          classes = Seq("ui-virtualized-page-status")
          text(pageStatusProperty) {}
        }
        renderPagingControl(PagingTexts.next, pageDelta = 1)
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
  private def renderPagingControl(label: RuntimeMessage, pageDelta: Int)(using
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

      if (live) {
        def activate(): Unit = if (enabled) setPageOffset(offset)

        on("click", EventRule.prevent)(_ => activate())
        // role="button" promises Space activation; by itself a link only activates on Enter.
        on("keydown", Keys(" ").plain.prevent)(_ => activate())
      }
    }

  protected def requestPageLoad(start: Int, end: Int): Unit =
    if (live) {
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
      case RemoteListChange.Reset()       =>
        resetMeasurements()
        if (Option(currentRemoteItems).exists(_.isOtherQuery)) toFirstRow()
      case RemoteListChange.Structural(_) => resetMeasurements()
      case _                              => ()
    }
    bumpRemoteState()
    refreshItemState()
  }

  /** Where the user was in one answer is nowhere in another one. */
  private def toFirstRow(): Unit = if (live && !hydrating) {
    initialScrollIndex = -1
    soughtRow = -1
    pageIndexProperty.set(0)
    if (scrollTopProperty.get != 0.0) {
      scrollTopProperty.set(0.0)
      scrollViewportTo(0.0)
    }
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
          live && remote.loadedLength == 0 &&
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

  /** What the viewport's `scroll` tells. */
  private[control] def scrolled(event: UiEvent): Unit =
    if (isServed) {
      if (!growsWithPage) servedScrollTop(event.scrollTop)
      onScrollLeftChanged(event.scrollLeft)
    } else
      event.raw match {
        case raw: dom.Event =>
          raw.currentTarget match {
            case element: dom.html.Element => updateScrollState(element)
            case _                         => ()
          }
        case _ => ()
      }

  private def servedScrollTop(top: Double): Unit = {
    if (soughtRow >= 0 && mountedRow(soughtRow).isEmpty) soughtRow = -1 // The user has gone elsewhere.
    scrollTopProperty.set(math.max(0.0, top))
  }

  /** Scrolls the viewport, in whichever browser it is. */
  private[control] def scrollViewportTo(top: Double): Unit = viewportHost.foreach(_.scrollTopTo(top))

  private[control] def viewportHost: Option[HostElement] =
    Option(viewportComponent).flatMap(_.hostNodeOption).collect { case host: HostElement => host }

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
      viewportMeasureFrame = dom.window.requestAnimationFrame { _ =>
        runScheduledViewportMeasure {
          domElement(viewportComponent).foreach { viewport =>
            measureViewport(viewport.clientWidth.toDouble, viewport.clientHeight.toDouble)
          }
        }
      }
      ()
    }

  private[control] def runScheduledViewportMeasure(measure: => Unit): Unit = {
    viewportMeasureScheduled = false
    viewportMeasureFrame = 0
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
  protected def observeViewportSize(): Unit = if (browserRendering) {
    own(Subscription.onClose {
      if (viewportMeasureFrame != 0) dom.window.cancelAnimationFrame(viewportMeasureFrame)
      viewportMeasureFrame = 0
      viewportMeasureScheduled = false
    })

    domElement(viewportComponent).foreach { element =>
      val observer = new dom.ResizeObserver((_, _) => scheduleViewportMeasure())
      observer.observe(element)
      own(Subscription.onClose(observer.disconnect()))
    }

    // A js.Function1, not a Scala function: the implicit conversion would allocate a new JS
    // closure per use, and removeEventListener would then never see the one that was added.
    val listener: js.Function1[dom.Event, Unit] = _ => scheduleViewportMeasure()
    dom.window.addEventListener("resize", listener)
    own(Subscription.onClose(dom.window.removeEventListener("resize", listener)))
  }

  // --- rows of a page on a server ------------------------------------------

  // There the rows stand one below the other, between two empty boxes in place of all the others. A row that turns out
  // higher than was thought moves those below it at once, without an answer of the page's, and a scroll changes two
  // heights and not every row's distance from the top.
  private val spaceBefore = Property(0.0)
  private val spaceAfter  = Property(0.0)

  /** The rows, and in a page that runs on a server the space before and after them. */
  private[control] def renderRows(rows: AbstractComponent ?=> Unit)(using AbstractComponent): Unit = {
    def space(height: Property[Double]): Unit = div {
      style { css("height", height.map(Css.px)) }
      summon[Div].setAttribute("aria-hidden", "true")
    }
    if (isServed) space(spaceBefore)
    rows
    if (isServed) space(spaceAfter)
  }

  /** How high everything before the first row shown and after the last is. */
  private[control] def setSpaces(before: Double, after: Double): Unit = {
    spaceBefore.set(math.max(0.0, before))
    spaceAfter.set(math.max(0.0, after))
  }

  // What the browser measures of many rows comes in one message, and is taken as one.
  private val rowMeasurements      = mutable.LinkedHashMap.empty[Int, (AnyRef, Double)]
  private val rowMeasurementsCount = Property(0)

  /** The browser has measured the row at `index`, which was thought to be `estimate` high. What it says is a stranger's
    * word: rows without a height would all have to be there at once.
    */
  private[control] def rowMeasured(index: Int, row: AnyRef, height: Double, estimate: Double): Unit = if (height > 0) {
    rowMeasurements.update(index, (row, math.max(height, estimate / 8)))
    rowMeasurementsCount.set(rowMeasurementsCount.get + 1)
  }

  /** Hands `take` the measured rows, by index, whenever there are some. */
  private[control] def onRowsMeasured(take: Vector[(Int, AnyRef, Double)] => Unit): Unit =
    own(rowMeasurementsCount.onChange { (_, _) =>
      val measured = rowMeasurements.iterator.map { case (index, (row, height)) => (index, row, height) }.toVector
      rowMeasurements.clear()
      if (measured.nonEmpty && !isDisposed) take(measured)
    })

  // How high the rows before the one that is scrolled to are is known when they are there. The browser brings that row
  // into sight then, and once more when it is no longer a placeholder.
  private var soughtRow = -1

  /** The row for `index`, if there is one. Asked on a page that runs on a server. */
  private[control] def mountedRow(index: Int): Option[ElementComponent] = None

  /** Shows the row that is scrolled to: as little as possible, or at the upper edge where `scrollTo` means that. */
  private[control] def showRow(row: HostElement): Unit = row.reveal()

  /** Brings the row at `index` into sight as soon as it is there. */
  private[control] def seekRow(index: Int): Unit = if (isServed) {
    soughtRow = index
    mountedRow(index).foreach(rowMounted(index, _))
  }

  private[control] def rowMounted(index: Int, row: ElementComponent): Unit = if (index == soughtRow) {
    if (itemAt(index).nonEmpty) soughtRow = -1
    row.hostNodeOption.collect { case host: HostElement => host }.foreach(showRow)
  }

  private var isRemeasuring = false

  /** Has the rows measured once more after their heights were forgotten: the browser tells only what changes. */
  private[control] def remeasureServed(measure: => Unit): Unit =
    if (!isRemeasuring) {
      isRemeasuring = true
      environment.dispatcher.execute { () =>
        isRemeasuring = false
        if (!isDisposed) environment.run("measured rows")(measure)
      }
    }

  // Whether the viewport is as high as all its rows, and the page around it scrolls.
  private var growsWithPage = false

  /** What [[observeViewportSize]] and [[scheduleViewportMeasure]] are in a page that runs on a server: the browser tells
    * the viewport's size, and keeps what is seen of `rows` in its place when rows come or go above it. Of a viewport that
    * nobody gave a height it tells what the window shows, as if it scrolled in one that high.
    */
  private[control] def observeServedViewport(rows: ElementComponent): Unit =
    for {
      viewport <- viewportHost
      surface  <- rows.hostNodeOption.collect { case host: HostElement => host }
    } own(viewport.watch(Watch.Viewport, List(surface), Nil) { size =>
      environment.dispatch {
        if (size(3) > VirtualizedCollection.TallestViewport)
          Engine.warning(
            s"A ${getClass.getSimpleName} of a page on a server is ${size(3).round} px high in the browser and shows " +
              s"${VirtualizedCollection.TallestViewport.round} px of its rows. Give it or the window around it a height, or let it page."
          )
        if (size(4) >= 0) servedScrollTop(size(4)) else if (growsWithPage) servedScrollTop(0)
        growsWithPage = size(4) >= 0
        measureViewport(math.min(size(2), VirtualizedCollection.WidestViewport), math.min(size(3), VirtualizedCollection.TallestViewport))
      }
    })

  /** Continuously measures a header element's height and writes it to `target`. The three controls
    * differ only in which element and property they provide.
    */
  protected def observeHeaderHeight(
      header: AbstractComponent | Null,
      target: Property[Double]
  ): Unit =
    if (isServed) header match {
      case header: ElementComponent =>
        header.onSizeHandler(size => if (math.abs(target.get - size.height) > 0.5) target.set(size.height))
      case _ => ()
    }
    else domElement(header).foreach { element =>
      val measure = () => {
        val value = math.max(0.0, element.offsetHeight.toDouble)
        if (math.abs(target.get - value) > 0.5) target.set(value)
      }
      val frame    = dom.window.requestAnimationFrame(_ => measure())
      val observer = new dom.ResizeObserver((_, _) => measure())
      observer.observe(element)
      own(Subscription.onClose {
        dom.window.cancelAnimationFrame(frame)
        observer.disconnect()
      })
    }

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
    if (showsCrawlWindow) {
      val (offset, limit) = crawlWindow.get
      val start           = math.min(offset, total)
      (start, math.min(total, start + limit))
    } else if (isPaging) {
      pageRange(total)
    } else {
      val top    = scrollTopProperty.get
      val height = viewportHeightProperty.get
      if (!isServed) geometry.visibleRange(total, top, height)
      else {
        val ahead = math.min(height, VirtualizedCollection.FarthestAhead)
        (geometry.visibleRange(total, top - ahead, height)._1, geometry.visibleRange(total, top + ahead, height)._2)
      }
    }

  /** Slice to show during server rendering, or None. CrawlableCollection overrides this.
    */
  protected def crawlWindow: Option[(Int, Int)] = None

  // --- loading more --------------------------------------------------------

  /** Loads what the visible range lacks: the page wherever pages are turned, the rows around a scroll position only
    * where somebody scrolls.
    */
  protected def loadVisible(start: Int, end: Int): Unit =
    if (isPaging) requestPageLoad(start, end)
    else if (live) requestLazyLoadIfNecessary(start, end)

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
        // What is there at either end is not asked for again: its rows would be made once more, under the user's hands.
        var from = pageFrom
        var to   = pageTo
        while (from < to && remote.isRangeLoaded(from, from + 1)) from += 1
        while (from < to && remote.isRangeLoaded(to - 1, to)) to -= 1
        // Deduplication belongs to RemoteListProperty: identical requests share a Future there. The
        // control need not keep bookkeeping for them.
        if (from < to) discardResult(remote.ensureRangeLoaded(from, to))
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

private[control] object VirtualizedCollection {

  /** More than the largest screen shows: a page on a server makes no more rows, however high the browser says it is. */
  final val TallestViewport = 8192.0

  /** And no more columns of a grid. */
  final val WidestViewport = 16384.0

  /** On a server the rows of one screen more on either side are there before anybody has scrolled to them: what is asked
    * for when it is seen comes after the way to the server and back. How far that has to reach depends on how fast the user
    * scrolls and not on how high the list is, so a tall one has no more than this.
    */
  final val FarthestAhead = 800.0
}
