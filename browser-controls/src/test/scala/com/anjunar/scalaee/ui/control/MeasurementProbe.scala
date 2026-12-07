package com.anjunar.scalaee.ui.control

import com.anjunar.scalaee.ui.control.data.ListDataSource
import com.anjunar.scalaee.ui.browser.testkit.{TestRender, TestRoot}
import com.anjunar.scalaee.ui.control.virtualized.{CollectionDisplayMode, FixedRowGeometry, ItemGeometry, VirtualizedCollection}
import com.anjunar.scalaee.property.ListProperty

/** Minimal VirtualizedCollection that observes only whether a measurement notifies its follow-ups.
  */
private final class MeasurementProbe(itemCount: Int = 0, crawlOffset: Int = 0)
    extends VirtualizedCollection[String](
      ListDataSource.of(ListProperty((0 until itemCount).map(_.toString)*))
    ) {

  override val tagName: String = "div"

  var notifications: Int        = 0
  var viewportWidthSeen: Double = 0.0

  override protected val geometry: ItemGeometry =
    new FixedRowGeometry(rowHeight = () => 20.0, headerHeightValue = () => 0.0, overscanRows = 0)

  override protected def renderableCount: Int     = dataSource.totalLength
  override protected def recomputeVisible(): Unit = ()
  override protected def handleLocalItemsChange(change: ListDataSource.Change[String]): Unit = ()

  override protected def onViewportWidthMeasured(width: Double): Unit =
    viewportWidthSeen = width

  override protected def onViewportMeasured(): Unit = {
    notifications += 1
    if (hydrating) hydrating = false
  }

  def startHydrating(): Unit = hydrating = true
  def hydratingNow: Boolean  = hydrating

  override protected def crawlWindow: Option[(Int, Int)] =
    Option.when(crawlOffset > 0)(crawlOffset -> 5)

  override protected def scheduleViewportMeasure(): Unit = ()

  /** Mounts the probe into `root` and initializes it as a browser mount, hydrating while `root`'s deferred hydration
    * is pending (1.x passed a `BrowserLifecycleCursor`).
    */
  def initializeBrowserMode(root: TestRoot, explicitPaging: Boolean = false): Unit = {
    TestRender.mount(this, root)
    browserRendering = true
    hydrating = root.isHydrationPending
    if (explicitPaging) configureDisplayMode(CollectionDisplayMode.Paging)
    enableDefaultBrowserScrolling()
  }

  def displayModeNow: CollectionDisplayMode = displayModeProperty.get
  def initialScrollIndexNow: Int            = initialScrollIndex

  override def compose(): Unit = ()
}
