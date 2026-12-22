package com.anjunar.scalaee.ui.control

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.datagrid.DataGrid
import com.anjunar.scalaee.ui.control.datagrid.DataGrid.*
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.browser.{UriComponent, UrlScope}
import com.anjunar.scalaee.ui.control.data.{RemoteListProperty, RemoteLoader, RemotePage}
import com.anjunar.scalaee.ui.html.ClassDsl.addClass
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.browser.{RequestContext, RequestHeaders}
import com.anjunar.scalaee.property.{ReadOnlyListProperty, Subscription, ListProperty}
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.control.data.ListDataSource
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

class DataGridSpec extends AnyFlatSpec with UiSuite with Matchers {

  "DataGrid SSR" should "render only the visible local grid cells" in {
    val html = renderGrid((0 until 30).map(index => s"Item $index")) {
      scrolling = true
    }

    html should include("ui-data-grid")
    html should not include "ui-data-grid-header-slot"
    html should include regex "ui-data-grid-viewport[^>]*overflow: auto"
    html should include("0:Item 0")
    html should include("9:Item 9")
    html should not include "10:Item 10"
  }

  it should "render no footer at all in scrolling mode" in {
    val html = renderGrid((0 until 30).map(index => s"Item $index")) {
      scrolling = true
    }

    html should not include ">Previous</a>"
    html should not include ">Next</a>"
    html should not include "ui-virtualized-page-status"
    html should not include "ui-data-grid-footer"
    html should not include "ui-virtualized-footer"
  }

  it should "render the pager for crawlers by default, without a control to switch the mode" in {
    val html = renderGrid((0 until 30).map(index => s"Item $index"))()

    html should include("ui-data-grid-footer")
    html should include(">Previous</a>")
    html should include("Page 1 of 3")
    html should include(">Next</a>")
    html should not include "ui-virtualized-mode-button"
    html should not include "Switch to"
  }

  it should "stretch fixed grid columns to the viewport width" in {
    val html = renderGrid((0 until 4).map(index => s"Item $index")) {
      itemWidthPx = 300
      gapPx = 20
    }

    html should include regex "padding: 20(?:\\.0)?px"
    html should include regex "width: 370(?:\\.0)?px"
    html should include regex "left: 410(?:\\.0)?px"
  }

  it should "render unloaded remote ranges as placeholder cells" in {
    val remote = remoteMembers(pageSize = 5)
    remote.totalCountProperty.set(Some(20))
    remote.hasMoreProperty.set(true)

    val html = UiServer.renderToString()(new GridRoot(remote))

    html should include("ui-data-grid-cell-loading")
    html should include("remote-placeholder")
    html should include("Loading 5")
    html should include("left: 400px")
  }

  it should "render crawlable windows from its component cookie" in {
    val members = (0 until 20).map(index => s"Member $index")
    val html    = UiServer.renderToString()(new CrawlTestRoot(
          cookieHeader = Some(
            s"ui-crawl-members-grid=${UriComponent.encode("5:4:")}"
          )
        ) {
          override protected def content(using AbstractComponent): Unit =
            dataGrid[String](ListProperty(members*)) {
              itemWidthPx = 400
              itemHeightPx = 100
              gapPx = 0
              overscanRows = 0
              crawlable = true
              crawlId = "members-grid"
              cellRenderer = cellBody
            }
        })

    html should not include "4:Member 4"
    html should include("5:Member 5")
    html should include("8:Member 8")
    html should not include "9:Member 9"
    html should include("top: 200px")
    html should not include "offset="
    html should not include "limit="
  }

  it should "compose fixed toolbar, scrolling header and placeholder slots" in {
    val loading = remoteMembers(pageSize = 5)
    loading.loadingProperty.set(true)

    val loadingHtml = renderConfiguredGrid(loading) {
      loadingPlaceholder {
        div {
          addClass("custom-grid-loading")
          text("Custom loading") {}
        }
      }
      header {
        div {
          addClass("custom-grid-header")
          text("Grid header") {}
        }
      }
      toolbar {
        div {
          addClass("custom-grid-toolbar")
          text("Grid controls") {}
        }
      }
    }

    loadingHtml should include("custom-grid-loading")
    loadingHtml should include("Custom loading")
    loadingHtml should include("ui-data-grid-header-slot")
    loadingHtml should include("custom-grid-header")
    loadingHtml should include("ui-data-grid-toolbar-slot")
    loadingHtml should include("custom-grid-toolbar")
    loadingHtml should include("Grid controls")
    loadingHtml should include("ui-data-grid-footer")
    loadingHtml.indexOf("custom-grid-toolbar") should be < loadingHtml.indexOf(
      "ui-data-grid-viewport"
    )
    loadingHtml.indexOf("custom-grid-header") should be > loadingHtml.indexOf(
      "ui-data-grid-viewport"
    )

    val emptyHtml = renderConfiguredGrid(ListProperty[String]()) {
      emptyPlaceholder {
        div {
          addClass("custom-grid-empty")
          text("Nothing here yet") {}
        }
      }
    }

    emptyHtml should include("custom-grid-empty")
    emptyHtml should include("Nothing here yet")
  }

  it should "reserve a full-width paging header in card-row units" in {
    val html = renderGrid((0 until 5).map(index => s"Item $index")) {
      pageSize = 3
      gapPx = 16
      headerRows = 2
      header {
        div { text("Two card rows") {} }
      }
    }

    html should include regex "ui-data-grid-header-slot[^>]*style=\"[^\"]*width: 100%"
    html should include regex "min-height: 216(?:\\.0)?px"
    html should include("0:Item 0")
    html should include("2:Item 2")
    html should not include "3:Item 3"
  }

  it should "page the content header away after the first page" in {
    val html = UiServer.renderToString()(new ElementComponent {
          override val tagName: String = "main"

          override def compose(): Unit =
            DslLayer.render(this) {
              UrlScope.provide(
                UrlScope(() => "/grid?articles.offset=3&articles.limit=3") { (_, _) => () }
              )
              dataGrid[String](ListProperty((0 until 8).map(index => s"Item $index")*)) {
                itemWidthPx = 400
                itemHeightPx = 100
                gapPx = 0
                paging = true
                pageSize = 3
                crawlId = "articles"
                header {
                  div { text("Article introduction") {} }
                }
                cellRenderer = cellBody
              }
            }
        })

    html should include regex "ui-data-grid-header-slot[^>]*style=\"[^\"]*display: none"
    html should include("3:Item 3")
    html should not include "2:Item 2"
  }

  "DataGrid cell stability" should "reposition cells on a viewport resize without remounting them" in {
    val items   = ListProperty((0 until 6).map(index => s"Item $index")*)
    val cursor  = new SsrRoot()
    val renders = new CountingRenderer
    var control: DataGrid[String] = null

    val root = Runtime.mountRoot(
      new ElementComponent {
        override val tagName: String = "main"

        override def compose(): Unit =
          DslLayer.render(this) {
            control = dataGrid[String](items) {
              itemWidthPx = 400
              itemHeightPx = 100
              gapPx = 0
              overscanRows = 0
              scrolling = true
              cellRenderer = renders.renderer
            }
          }
      },
      cursor,
      UiServer.environment()
    )

    renders.mounted shouldBe (0 until 6).toVector
    cursor.collectHtml() should not include "left: 800px"

    // Two columns become three: every cell after the first moves, none is composed again.
    control.applyViewportSize(1200.0, 400.0)

    renders.mounted shouldBe (0 until 6).toVector
    renders.unmounted shouldBe Vector.empty
    cursor.collectHtml() should include("left: 800px")
    cursor.collectHtml().split("ui-data-grid-cell\"").length - 1 shouldBe 6
    visibleText(cursor.collectHtml()) should include(
      "0:Item 01:Item 12:Item 23:Item 34:Item 45:Item 5"
    )

    Runtime.unmount(root)
  }

  it should "mount and unmount exactly the row that enters and leaves on a one-row scroll" in {
    val items   = ListProperty((0 until 30).map(index => s"Item $index")*)
    val cursor  = new SsrRoot()
    val renders = new CountingRenderer
    var control: DataGrid[String] = null

    val root = Runtime.mountRoot(
      new ElementComponent {
        override val tagName: String = "main"

        override def compose(): Unit =
          DslLayer.render(this) {
            control = dataGrid[String](items) {
              itemWidthPx = 400
              itemHeightPx = 100
              gapPx = 0
              overscanRows = 0
              scrolling = true
              cellRenderer = renders.renderer
            }
          }
      },
      cursor,
      UiServer.environment()
    )

    renders.mounted shouldBe (0 until 10).toVector

    control.scrollTopProperty.set(100)

    renders.mounted shouldBe (0 until 12).toVector
    renders.unmounted shouldBe Vector(0, 1)
    visibleText(cursor.collectHtml()) should include("2:Item 2")
    visibleText(cursor.collectHtml()) should include("11:Item 11")

    Runtime.unmount(root)
  }

  "DataGrid list lifecycle" should "track mutations and detach renderers on unmount" in {
    val items  = ListProperty("Alice", "Cara")
    val cursor = new SsrRoot()
    val root   = Runtime.mountRoot(new GridRoot(ListDataSource.of(items)), cursor, UiServer.environment())

    visibleText(cursor.collectHtml()) should include("0:Alice1:Cara")

    items.insert(1, "Bob")
    visibleText(cursor.collectHtml()) should include("0:Alice1:Bob2:Cara")

    items.update(0, "Ada")
    visibleText(cursor.collectHtml()) should include("0:Ada1:Bob2:Cara")
    visibleText(cursor.collectHtml()) should not include "Alice"

    items.removeAt(2)
    visibleText(cursor.collectHtml()) should include("0:Ada1:Bob")
    visibleText(cursor.collectHtml()) should not include "Cara"

    Runtime.unmount(root)
    val detachedHtml = cursor.collectHtml()
    items.add("Dora")
    cursor.collectHtml() shouldBe detachedHtml
  }

  private final case class PageQuery(index: Int, limit: Int)

  private def remoteMembers(pageSize: Int) = {
    val members = (0 until 20).map(index => s"Member $index")
    RemoteListProperty[String, PageQuery](
      loader = RemoteLoader { query =>
        val page = members.slice(query.index, query.index + query.limit)
        val next = query.index + page.length
        Future.successful(
          RemotePage[String, PageQuery](
            items = page,
            offset = Some(query.index),
            nextQuery = Option.when(next < members.length)(PageQuery(next, pageSize)),
            totalCount = Some(members.length),
            hasMore = Some(next < members.length)
          )
        )
      },
      initialQuery = PageQuery(0, pageSize),
      rangeQueryUpdater = Some((_, index, limit) => PageQuery(index, limit))
    )
  }

  private def renderGrid(itemsToRender: Seq[String])(
      extra: DataGrid[String] ?=> Unit = {}
  ): String = {
    val values = ListProperty[String]()
    values.setAll(itemsToRender)
    renderConfiguredGrid(values)(extra)
  }

  private def renderConfiguredGrid(itemsToRender: ReadOnlyListProperty[String])(
      extra: DataGrid[String] ?=> Unit
  ): String =
    renderConfiguredGrid(ListDataSource.of(itemsToRender))(extra)

  private def renderConfiguredGrid(itemsToRender: ListDataSource[String])(
      extra: DataGrid[String] ?=> Unit
  ): String =
    UiServer.renderToString()(new ElementComponent {
          override val tagName: String                      = "main"
          override def compose(): Unit =
            DslLayer.render(this) {
              dataGrid[String](itemsToRender) {
                itemWidthPx = 400
                itemHeightPx = 100
                gapPx = 0
                overscanRows = 0
                cellRenderer = cellBody
                extra
              }
            }
        })

  private def cellBody: Renderer[String] =
    (item: String | Null, index: Int) =>
      div {
        if (item == null) addClass("remote-placeholder")
        text(if (item == null) s"Loading $index" else s"$index:$item") {}
      }

  private def visibleText(html: String): String =
    html.replaceAll("<!--.*?-->", "").replaceAll("<[^>]+>", "")

  /** Records every renderer invocation and every disposal of the cell it rendered into, so a test
    * can tell a repositioned cell from a remounted one.
    */
  private final class CountingRenderer {
    var mounted: Vector[Int]   = Vector.empty
    var unmounted: Vector[Int] = Vector.empty

    val renderer: Renderer[String] =
      (item: String | Null, index: Int) => {
        mounted :+= index
        summon[AbstractComponent].own(Subscription.onClose { unmounted :+= index })
        div {
          if (item == null) addClass("remote-placeholder")
          text(if (item == null) s"Loading $index" else s"$index:$item") {}
        }
      }
  }

  private final class GridRoot(itemsProperty: ListDataSource[String]) extends ElementComponent {
    override val tagName: String = "main"

    override def compose(): Unit =
      DslLayer.render(this) {
        dataGrid[String](itemsProperty) {
          itemWidthPx = 400
          itemHeightPx = 100
          gapPx = 0
          overscanRows = 0
          cellRenderer = cellBody
        }
      }
  }
}
