package com.anjunar.scalaee.ui.control

import com.anjunar.scalaee.property.{ListProperty, Property, Subscription}
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.browser.{AsyncRenderContext, ElementSize, Engine, HostElement, HydrationSession, NodeParent, PageCookies, RenderRoot, TextNode, Watch}
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, Runtime}
import com.anjunar.scalaee.ui.control.data.ListDataSource
import com.anjunar.scalaee.ui.control.table.TableColumn.{cellValueFactory, cellValueFactory_=, column}
import com.anjunar.scalaee.ui.control.table.TableView.tableView
import com.anjunar.scalaee.ui.control.table.{TableColumn, TableDirection, TableView}
import com.anjunar.scalaee.ui.control.virtuallist.VirtualListView
import com.anjunar.scalaee.ui.control.virtuallist.VirtualListView.*
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.ssr.{SsrHostElement, UiServer}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable

/** A list in a tree that lives on a server, built on the nodes of a server render as Scala EE Remote builds its own: the
  * browser that shows it keeps its place in a cookie, and brings the row that is scrolled to under the upper edge.
  */
class LivingTreeSpec extends AnyFlatSpec with UiSuite with Matchers {
  import LivingTreeSpec.*

  private def list(cookies: String): (Browser, VirtualListView[String]) = {
    val browser = new Browser(cookies)
    val page    = new Page(browser.entries)
    Runtime.mountRoot(page, browser, UiServer.environment())
    (browser, page.list)
  }

  "A list in a living tree" should "begin where the browser's cookie says that the last visit ended" in {
    val (browser, _) = list(s"other=1; ui-crawl-kept=${Engine.encodeUriComponent("300:50:")}")
    browser.show(height = 400)

    browser.viewport.scrolledTo should contain(12000.0)
    browser.rows should contain("Entry 300")
    browser.rows should not contain "Entry 0"
    browser.viewport.scrolledToRow.map(_.textContent) should contain("Entry 300")
  }

  it should "keep its place in the browser that shows it, also when the rows turn out higher" in {
    val (browser, list) = this.list("")
    browser.show(height = 400)
    list.scrollTopProperty.set(8000)
    browser.kept shouldBe "200:50:"

    // The browser has not scrolled, but ten rows more are above the edge than the page thought.
    browser.measure("Entry 190", height = 440)
    browser.kept shouldBe "190:50:"
  }

  it should "bring the row that is scrolled to under the upper edge, once it is there" in {
    val (browser, list) = this.list("")
    browser.show(height = 400)
    list.scrollTo(500)

    browser.rows should contain("Entry 500")
    browser.viewport.scrolledTo.last shouldBe 20000.0
    browser.viewport.scrolledToRow.map(_.textContent) should contain("Entry 500")
  }

  it should "show its last rows once it ends before the place that the browser is at" in {
    val (browser, list) = this.list("")
    browser.show(height = 400)
    list.scrollTopProperty.set(20000)
    browser.rows should contain("Entry 500")

    browser.entries.removeRange(600, 1000)
    browser.viewport.scrolledToRow shouldBe None

    browser.entries.removeRange(40, 600)
    browser.rows should contain("Entry 39")
    browser.viewport.scrolledToRow.map(_.textContent) should contain("Entry 39")
  }

  "A table in a living tree" should "begin at its right edge if it is read from there" in {
    val browser = new Browser("")
    Runtime.mountRoot(new RightToLeft(browser.entries), browser, UiServer.environment())
    browser.tableViewport.report(Watch.Viewport, Vector(600, 400, 600, 400, -1))
    browser.tableViewport.scrolledLeftTo should contain theSameElementsAs Seq(300.0)
  }
}

object LivingTreeSpec {

  private final class Page(entries: ListProperty[String]) extends ElementComponent {
    val tagName: String               = "main"
    var list: VirtualListView[String] = null

    override def compose(): Unit = DslLayer.render(this) {
      list = virtualList(ListDataSource.of(entries)) {
        crawlable = true
        crawlId = "kept"
        estimateHeight = 40
        overscanPx = 0
        cellRenderer = (entry: String | Null, _: Int) => text(String.valueOf(entry)) {}
      }
    }
  }

  private final class RightToLeft(entries: ListProperty[String]) extends ElementComponent {
    val tagName: String = "main"

    override def compose(): Unit = DslLayer.render(this) {
      val _ = tableView(ListDataSource.of(entries)) {
        TableView.direction = TableDirection.RightToLeft
        Seq("Name", "Size", "Date").foreach(name => column[String, String](name) { TableColumn.prefWidth = 300; cellValueFactory = row => Property(row.value) })
      }
    }
  }

  /** The root of the tree, and the browser that shows it. */
  private final class Browser(before: String) extends AbstractComponent with RenderRoot {
    private val container = new Element("")
    private var last      = ""
    val entries           = ListProperty((0 until 1000).map(index => s"Entry $index")*)

    private[ui] def nodeParent: NodeParent                     = container
    def isBrowser: Boolean                                     = false
    override def isLive: Boolean                               = true
    def asyncContext: Option[AsyncRenderContext]               = None
    private[ui] def hydrationSession: HydrationSession | Null  = null
    override private[ui] def createHostNode(): HostNode | Null = container
    override private[ui] val cookies: PageCookies              = new PageCookies {
      def all: String             = before
      def set(text: String): Unit = last = text
    }

    def tableViewport: Element = container.below.find(_.hasClass("ui-table-viewport")).get
    def viewport: Element      = container.below.find(_.hasClass("ui-virtual-list-viewport")).get
    def cells: Vector[Element] = container.below.filter(_.hasClass("ui-virtual-list-cell"))
    def rows: Vector[String]   = cells.map(_.textContent)
    def kept: String           = Engine.decodeUriComponent(last.stripPrefix("ui-crawl-kept=").takeWhile(_ != ';'))

    def show(height: Double): Unit                 = viewport.report(Watch.Viewport, Vector(600, height, 600, height, -1))
    def measure(row: String, height: Double): Unit =
      cells.find(_.textContent == row).get.sizes.foreach(_(new ElementSize(600, height, 600, height)))
  }

  /** An element of a server render whose tree lives on. */
  private final class Element(name: String) extends SsrHostElement(name) {
    private val watches = mutable.LinkedHashMap.empty[Int, Vector[Double] => Unit]
    val sizes           = mutable.ArrayBuffer.empty[ElementSize => Unit]
    val scrolledTo      = mutable.ArrayBuffer.empty[Double]
    var scrolledToRow   = Option.empty[Element]
    val scrolledLeftTo  = mutable.ArrayBuffer.empty[Double]

    override def isLive: Boolean                                      = true
    override private[ui] def newElement(tagName: String): HostElement = new Element(tagName)

    override def onSize(handler: ElementSize => Unit): Subscription = {
      sizes += handler
      Subscription.onClose { sizes -= handler }
    }
    override private[ui] def watch(kind: Int, others: List[HostElement], numbers: List[Double])(report: Vector[Double] => Unit): Subscription = {
      watches(kind) = report
      Subscription.onClose { watches -= kind }
    }
    override private[ui] def scrollTopTo(top: Double): Unit        = scrolledTo += top
    override private[ui] def scrollLeftTo(left: Double): Unit      = scrolledLeftTo += left
    override private[ui] def scrollTopTo(inner: HostElement): Unit = scrolledToRow = Some(inner.asInstanceOf[Element])

    def report(kind: Int, numbers: Vector[Double]): Unit = watches(kind)(numbers)
    def hasClass(name: String): Boolean                  = attribute("class").exists(_.split(' ').contains(name))
    def below: Vector[Element]                           =
      childNodes.iterator.collect { case inner: Element => inner +: inner.below }.flatten.toVector
    def textContent: String                              = childNodes.iterator.map {
      case text: TextNode => text.getText
      case inner: Element => inner.textContent
      case _              => ""
    }.mkString
  }
}
