package com.anjunar.scalaee.ui.control.virtualized

import com.anjunar.scalaee.ui.control.CrawlCookieState
import com.anjunar.scalaee.ui.control.data.{RemoteListDataSource, RemoteSort}
import com.anjunar.scalaee.property.{Subscription, Property}
import com.anjunar.scalaee.ui.browser.Rendering
import org.scalajs.dom

/** Crawlability of a virtualized collection.
  *
  * A crawler cannot scroll. The control therefore renders a fixed server-side slice; its position
  * comes from a cookie per control ID. Paging, when enabled, is exposed by the shared footer pager.
  *
  * Before P3-1, this block existed three times in TableView, DataGrid, and VirtualListView in three
  * no-longer-equivalent versions.
  *
  * '''Cookie rather than query parameters''' -- decided in P3-2. The state remains in the cookie.
  * It describes where a visitor was in a list, not what the page displays; it belongs in the URL
  * only if it should be shareable, which it explicitly should not. Anyone reviving the CHANGE.md
  * proposal (`?table.offset=…`) must reverse this decision rather than merely restore its
  * implementation.
  */
trait CrawlableCollection[T] { self: VirtualizedCollection[T] =>

  /** Control name for the error message when the crawl ID is missing. */
  protected def crawlControlName: String

  /** Number of elements a crawl slice contains by default. */
  protected def crawlDefaultLimit: Int

  val crawlableProperty: Property[Boolean]      = Property(false)
  val crawlIdProperty: Property[Option[String]] = Property(None)

  protected var crawlState: CrawlCookieState.State =
    CrawlCookieState.State(0, crawlDefaultLimit, None)

  protected var resolvedCrawlId: Option[String] = None

  protected def crawlParams: (Int, Int) = crawlState.offset -> crawlState.limit

  override protected def crawlWindow: Option[(Int, Int)] =
    Option.when(crawlableProperty.get)(crawlParams)

  /** Whether there is a browser that keeps the place of this list for the next visit: this one, or the one that shows a
    * page on a server.
    */
  protected def hasKeeper: Boolean = browserRendering || Rendering.cookies(using this) != null

  /** Begins where the last visit ended, once the state is known. */
  protected def startAtKeptPlace(): Unit =
    if (hasKeeper && !isPaging && crawlState.offset > 0) {
      initialScrollIndex = crawlState.offset
      if (!hydrating) scrollTopProperty.set(topForIndex(crawlState.offset))
    }

  protected def initializeCrawlState(): Unit =
    if (crawlableProperty.get) {
      val id = CrawlCookieState.requireId(crawlIdProperty.get, crawlControlName)
      resolvedCrawlId = Some(id)
      crawlState = CrawlCookieState.resolve(
        id,
        crawlDefaultLimit,
        browserRendering
      )(using this)
    } else {
      resolvedCrawlId = None
      crawlState = CrawlCookieState.State(0, crawlDefaultLimit, None)
    }

  protected def refreshConfiguredCrawlState(): Unit = {
    initializeCrawlState()
    resolvedCrawlId match {
      case Some(id) => setAttribute("id", id)
      case None     => removeAttribute("id")
    }
    if (hasKeeper) initializeBrowserCrawlState()
    refreshItemState()
  }

  protected def initializeBrowserCrawlState(): Unit =
    resolvedCrawlId.foreach { _ =>
      val initialSorting = crawlState.sorting
      val activeSorting  =
        Option(currentRemoteItems).fold(Vector.empty[RemoteSort])(_.getSorting)

      crawlState = crawlState.withSorting(initialSorting.getOrElse(activeSorting))
      persistCrawlState(crawlState)

      for {
        sorting <- initialSorting
        remote  <- Option(currentRemoteItems)
        if remote.supportsSorting && sorting != activeSorting
      } scheduleSortingRestore(remote, sorting)
    }

  protected def persistCrawlState(state: CrawlCookieState.State): Unit =
    resolvedCrawlId.foreach(id => CrawlCookieState.write(id, state, browserRendering)(using this))

  /** Applies cookie sorting state only in the next frame. During composition, reloading would pull
    * away the visible list currently being built.
    */
  protected def scheduleSortingRestore(
      remote: RemoteListDataSource[T],
      sorting: Vector[RemoteSort]
  ): Unit = {
    var active          = true
    def restore(): Unit = if (active) discardResult(remote.applySorting(sorting))
    val frame           =
      if (browserRendering) dom.window.requestAnimationFrame(_ => restore())
      else {
        environment.dispatcher.execute(() => restore())
        0
      }
    own(Subscription.onClose {
      active = false
      if (frame != 0) dom.window.cancelAnimationFrame(frame)
    })
  }

  override protected def onRemoteSortingChanged(sorting: Vector[RemoteSort]): Unit =
    if (hasKeeper && resolvedCrawlId.nonEmpty) {
      crawlState = crawlState.withSorting(sorting)
      persistCrawlState(crawlState)
    }

  /** Moves to the position restored from the cookie and releases hydration.
    *
    * Releasing hydrating is essential: while it remains pending, the control keeps rendering the
    * crawl slice and loads nothing more.
    *
    * A position beyond the items that are known so far waits for the load that tells of them.
    */
  override protected def onViewportMeasured(): Unit =
    if (initialScrollIndex > 0 && !(remoteLoading && initialScrollIndex >= renderableCount)) {
      val index         = initialScrollIndex
      val nextScrollTop = topForIndex(index)
      hydrating = false
      scrollViewportTo(nextScrollTop)
      scrollTopProperty.set(nextScrollTop)
      initialScrollIndex = -1
      recomputeVisible()
      seekRow(index)
    } else if (hydrating) {
      hydrating = false
      recomputeVisible()
    }

  protected def persistVisibleScrollOffset(): Unit =
    if (hasKeeper && !hydrating && resolvedCrawlId.nonEmpty && !isPaging) {
      val total  = renderableCount
      val offset =
        if (total <= 0) 0
        else
          math.min(
            total - 1,
            geometry.indexForOffset(math.max(0.0, scrollTopProperty.get - geometry.headerOffset))
          )

      if (offset != crawlState.offset) {
        crawlState = crawlState.copy(offset = offset)
        persistCrawlState(crawlState)
      }
    }
}
