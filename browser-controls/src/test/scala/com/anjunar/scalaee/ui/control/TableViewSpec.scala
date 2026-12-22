package com.anjunar.scalaee.ui.control

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.table.TableColumn
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView
import com.anjunar.scalaee.ui.control.table.TableView.*
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.browser.{UriComponent, UrlScope}
import com.anjunar.scalaee.ui.control.data.{RemoteListProperty, RemoteLoader, RemotePage, RemoteSort}
import com.anjunar.scalaee.ui.html.ClassDsl.{addClass, classes, classes_=}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.browser.{RequestContext, RequestHeaders}
import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.statement.dynamic
import com.anjunar.scalaee.ui.control.data.ListDataSource
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future
import com.anjunar.scalaee.ui.control.table.TableDirection
import com.anjunar.scalaee.ui.viewport.Viewport

class TableViewSpec extends AnyFlatSpec with UiSuite with Matchers {

  "Column navigation" should "keep SSR deterministic for reference and index requests" in {
    var rowEvents    = 0
    var columnEvents = 0
    val html         = renderTable(Seq("Ada")) {
      val table  = summon[TableView[String]]
      val target = column[String, String]("Other") { prefWidth = 1200.0 }
      table.onScrollToProperty.set(Some(_ => rowEvents += 1))
      table.onScrollToColumnProperty.set(Some(_ => columnEvents += 1))
      table.scrollTo(0)
      table.scrollToColumn(target)
      table.scrollToColumnIndex(1)
      table.scrollToColumnIndex(-1)
      table.scrollToColumn(null)
      val foreign = new TableColumn[String, String]("Foreign")
      table.scrollToColumn(foreign)
      foreign.dispose()
      table.scrollLeftProperty.get shouldBe 0.0
      table.selectedIndexProperty.get shouldBe -1
    }
    html should include("Ada")
    html should include("Other")
    html should include regex "translateX\\(-0(?:\\.0)?px\\)"
    rowEvents shouldBe 0
    columnEvents shouldBe 0
  }

  it should "render a deterministic right-to-left table while keeping native scrolling normalized" in {
    val html = renderTable(Seq("Ada")) {
      direction = TableDirection.RightToLeft
    }

    html should include("dir=\"rtl\"")
    html should include("direction: rtl")
    html should include("direction: ltr")
    html should include regex "translateX\\(-0(?:\\.0)?px\\)"
  }

  "Table menu" should "remain opt-in and disappear with the header" in {
    renderTable(Seq("Ada")) {} should not include "ui-table-column-menu"
    renderTable(Seq("Ada")) {
      tableMenuButtonVisible = true
      showHeader = false
    } should not include "ui-table-column-menu"
  }

  it should "render only a disabled trigger during SSR in a Viewport" in {
    val html = UiServer.renderToString()(new ElementComponent {
          override val tagName                       = "main"
          override def compose(): Unit = DslLayer.render(this) {
            Viewport.viewport {
              tableView(ListProperty("Ada")) {
                tableMenuButtonVisible = true
                column[String, String]("Name") {}
              }
            }
          }
        })
    html should include("ui-table-column-menu-button")
    html should include("aria-expanded=\"false\"")
    html should include("disabled")
    html should not include "ui-table-column-menu-panel"
  }

  "TableView SSR" should "render the crawlable cookie range without URL paging state" in {
    val members = (0 until 20).map(index => s"Member $index")

    val html = UiServer.renderToString()(new CrawlTestRoot(
          cookieHeader = Some(
            s"ui-crawl-members-table=${UriComponent.encode("5:5:")}"
          )
        ) {
          override protected def content(using AbstractComponent): Unit =
            tableView[String](ListProperty(members*)) {
              crawlable = true
              crawlId = "members-table"
              column[String, String]("Name") {
                prefWidth = 240.0
                cell { item => text(item) {} }
              }
            }
        })

    html should not include "Member 4"
    html should include("Member 5")
    html should include("Member 9")
    html should not include "Member 10"
    html should not include "offset="
    html should not include "limit="
    html should not include "More items..."
  }

  it should "compose columns and the scrolling content header in stable initial mount ranges" in {
    val html = renderTable(Seq("Alice", "Bob", "Cara")) {
      header {
        div {
          addClass("custom-table-body-header")
          text("Table body header") {}
        }
      }
    }

    html should include("ui-table-content-header")
    html should include("custom-table-body-header")
    html should include("Table body header")
    html should include("Alice")
    html.indexOf("ui:KeyedChildren:start") should be < html.indexOf("ui-table-header-cell")
    html.indexOf("ui-table-header-cell") should be < html.indexOf("ui:KeyedChildren:end")
  }

  it should "own every column header through a header row that carries its ARIA row index" in {
    val html = renderTable(Seq("Ada", "Grace")) {}

    html should include("role=\"rowgroup\"")
    html should include("class=\"ui-table-header-row\" role=\"row\" aria-rowindex=\"1\"")
    html should include("role=\"columnheader\"")
    html.indexOf("role=\"row\" aria-rowindex=\"1\"") should be < html.indexOf(
      "role=\"columnheader\""
    )
    // Body rows continue the numbering below the header row, and the count covers both.
    html should include("role=\"row\" aria-rowindex=\"2\"")
    html should include("role=\"row\" aria-rowindex=\"3\"")
    html should include("aria-rowcount=\"3\"")
  }

  it should "reserve content-header height in table-row units" in {
    val html = renderTable(Seq("Alice", "Bob", "Cara")) {
      rowHeight = 40
      headerRows = 2
      header {
        div { text("Two table rows") {} }
      }
    }

    html should include regex "min-height: 80(?:\\.0)?px"
  }

  it should "render variable row slots with a deterministic minimum before browser measurement" in {
    val html = renderTable(Seq("Alice", "Bob")) {
      rowHeight = 40
      variableRowHeight = true
    }

    html should include("ui-table-row-slot")
    html should include("height: auto")
    html should include regex "min-height: 40(?:\\.0)?px"
    html should include("Alice")
    html should include("Bob")
  }

  it should "restore the page from the route URL" in {
    val members = (0 until 25).map(index => s"Member $index")
    val html    = UiServer.renderToString()(new ElementComponent {
          override val tagName: String = "main"

          override def compose(): Unit =
            DslLayer.render(this) {
              UrlScope.provide(
                UrlScope(() => "/table?members.offset=10&members.limit=10") { (_, _) => () }
              )
              tableView[String](ListProperty(members*)) {
                crawlId = "members"
                column[String, String]("Name") {
                  cell { item => text(item) {} }
                }
              }
            }
        })

    html should include("Member 10")
    html should not include "Member 9"
    html should include("Page 2 of 3")
    html should include("ui-table-footer")
  }

  it should "render usable footer links during no-JavaScript SSR" in {
    val html = UiServer.renderToString()(new ElementComponent {
          override val tagName: String = "main"

          override def compose(): Unit =
            DslLayer.render(this) {
              UrlScope.provide(UrlScope(() => "/members") { (_, _) => () })
              tableView[String](
                ListProperty((0 until 15).map(index => s"Member $index")*)
              ) {
                crawlId = "members"
                paging = true
                pageSize = 5
                column[String, String]("Name") {
                  cell { item => text(item) {} }
                }
              }
            }
        })

    html should include("href=\"/members?members.offset=5&amp;members.limit=5\"")
    html should include("Page 1 of 3")
    html should not include "<button class=\"ui-virtualized-page-button\">Next</button>"
  }

  it should "apply an exact fixed height and keep the body viewport scrollable" in {
    val html = renderTable((0 until 40).map(index => s"Member $index")) {
      fixedHeight = 240.0
      scrolling = true
    }

    html should include("height: 240px")
    html should include("min-height: 240px")
    html should include("max-height: 240px")
    html should include("class=\"ui-table-viewport\"")
    html should include("overflow-y: auto")
  }

  it should "render no footer at all in scrolling mode" in {
    val html = renderTable((0 until 20).map(index => s"Member $index")) {
      scrolling = true
    }

    html should not include ">Previous</a>"
    html should not include ">Next</a>"
    html should not include "ui-virtualized-page-status"
    html should not include "ui-table-footer"
    html should not include "ui-virtualized-footer"
  }

  it should "render the pager for crawlers by default, without a control to switch the mode" in {
    val html = renderTable((0 until 20).map(index => s"Member $index")) {}

    html should include("ui-table-footer")
    html should include(">Previous</a>")
    html should include("Page 1 of 2")
    html should include(">Next</a>")
    html should not include "ui-virtualized-mode-button"
    html should not include "Switch to"
  }

  it should "hide the paging footer through the TableView DSL" in {
    val html = renderTable(Seq("Alice", "Bob")) {
      scrolling = true
      showFooter = false
    }

    html should include("overflow-y: auto")
    html should not include "ui-table-footer"
    html should not include "ui-virtualized-footer"
  }

  "TableView list lifecycle" should "track inserts, updates and removals without stale rows" in {
    val items  = ListProperty("Alice", "Cara")
    val cursor = new SsrRoot()
    val root   = Runtime.mountRoot(new MutableTableRoot(items), cursor, UiServer.environment())

    visibleText(cursor.collectHtml()) should include("AliceCara")

    items.insert(1, "Bob")
    visibleText(cursor.collectHtml()) should include("AliceBobCara")

    items.update(0, "Ada")
    visibleText(cursor.collectHtml()) should include("AdaBobCara")
    visibleText(cursor.collectHtml()) should not include "Alice"

    items.removeAt(2)
    visibleText(cursor.collectHtml()) should include("AdaBob")
    visibleText(cursor.collectHtml()) should not include "Cara"

    Runtime.unmount(root)
    val detachedHtml = cursor.collectHtml()
    items.add("Dora")
    cursor.collectHtml() shouldBe detachedHtml
  }

  "TableView RemoteListProperty" should "render unloaded ranges as placeholder rows" in {
    val remote = remoteMembers(pageSize = 5)
    remote.totalCountProperty.set(Some(20))
    remote.hasMoreProperty.set(true)

    val html = UiServer.renderToString()(new CrawlTestRoot(
          cookieHeader = Some(
            s"ui-crawl-remote-members-table=${UriComponent.encode("5:5:")}"
          )
        ) {
          override protected def content(using AbstractComponent): Unit =
            tableView[String](remote) {
              crawlable = true
              crawlId = "remote-members-table"
              column[String, String]("Name") {
                cell { item => text(item) {} }
              }
            }
        })

    html should include("ui-table-cell-loading-placeholder")
    html should include("top: 160px")
    html should not include "More items..."
  }

  it should "reflect remote sorting state in the header" in {
    val remote = remoteMembers(pageSize = 5)
    remote.sortingProperty.set(Vector(RemoteSort("name", ascending = false)))

    val html = UiServer.renderToString()(new SingleTableRoot(remote))

    html should include("ui-table-header-cell-sortable")
    html should include("ui-table-header-cell-sorted")
    html should include("ui-table-header-cell-sorted-desc")
  }

  "TableColumn header/cell classes" should "reach the separately created header and every data cell" in {
    var nameColumn: TableColumn[String, String] = null
    val cursor                                  = new SsrRoot()
    val root                                    = Runtime.mountRoot(
      new ElementComponent {
        override val tagName: String               = "main"
        override def compose(): Unit =
          DslLayer.render(this) {
            tableView[String](ListProperty("Ada", "Cara")) {
              nameColumn = column[String, String]("Name") {
                headerClasses = Seq("numeric-header")
                cellClasses = Seq("numeric-cell")
                cell { item => text(item) {} }
              }
            }
          }
      },
      cursor,
      UiServer.environment()
    )

    val initial = cursor.collectHtml()
    initial should include("numeric-header")
    // Both rows' cells carry the class, not just the first.
    (initial.split("numeric-cell").length - 1) shouldBe 2
    // The built-in header/cell classes are unaffected, not replaced.
    initial should include("ui-table-header-cell")
    initial should include("ui-table-cell")

    nameColumn.headerClasses = Seq("date-header")
    nameColumn.cellClasses = Seq("date-cell")
    val relabelled = cursor.collectHtml()
    relabelled should include("date-header")
    relabelled should not include "numeric-header"
    relabelled should include("date-cell")
    relabelled should not include "numeric-cell"

    Runtime.unmount(root)
  }

  "TableColumn cells" should "be made once when the table is mounted inside a batch, as a router mounts its page" in {
    // A router mounts its page from a holder's delivery (dynamic), so the page, and the table's configuration with it,
    // is composed inside Property's batch, whose writes are delivered when it ends (UI8: every cell of the landing
    // page was made a second time after hydration, and its server node replaced).
    var rendered                                = 0
    var nameColumn: TableColumn[String, String] = null
    val page                                    = new ElementComponent {
      override val tagName: String = "section"
      override def compose(): Unit =
        DslLayer.render(this) {
          tableView[String](ListProperty("Ada", "Cara")) {
            nameColumn = column[String, String]("Name") {
              cell { item => rendered += 1; text(item) {} }
            }
          }
        }
    }
    val cursor = new SsrRoot()
    val root   = Runtime.mountRoot(
      new ElementComponent {
        override val tagName: String = "main"
        override def compose(): Unit =
          DslLayer.render(this) { dynamic(Property[AbstractComponent](page)) }
      },
      cursor,
      UiServer.environment()
    )

    rendered shouldBe 2
    cursor.collectHtml() should include("Cara")

    // A renderer set later makes the cells anew.
    nameColumn.setCellRenderer(item => text(item.toUpperCase) {})
    cursor.collectHtml() should include("CARA")
    rendered shouldBe 2

    Runtime.unmount(root)
  }

  "TableColumn headerCell/sortIndicator" should "replace the default header text and sort arrow with composed content" in {
    var nameColumn: TableColumn[String, String] = null
    val remote                                  = remoteMembers(pageSize = 5)
    val cursor                                  = new SsrRoot()
    val root                                    = Runtime.mountRoot(
      new ElementComponent {
        override val tagName: String               = "main"
        override def compose(): Unit =
          DslLayer.render(this) {
            tableView[String](remote) {
              nameColumn = column[String, String]("Name") {
                sortable = true
                sortKey = "name"
                headerCell {
                  div { classes = Seq("custom-header"); text("Custom Name") {} }
                }
                sortIndicator { state =>
                  div {
                    classes = Seq("custom-sort-icon")
                    text(
                      state.map(s =>
                        if (!s.sorted) "none"
                        else if (s.ascending) s"up${s.priority}"
                        else s"down${s.priority}"
                      )
                    ) {}
                  }
                }
              }
            }
          }
      },
      cursor,
      UiServer.environment()
    )

    val initial = cursor.collectHtml()
    initial should include("custom-header")
    initial should include("Custom Name")
    initial should not include "\">Name<" // the default, unreplaced header text
    initial should include("custom-sort-icon")
    initial should include(">none<")
    initial should include("ui-table-header-cell-sort-indicator-custom")
    // The built-in sort classes/attributes stay -- CSS-level theming and ARIA keep working even
    // though the ::after arrow is suppressed for this column specifically.
    initial should include("ui-table-header-cell-sortable")

    // Drives the same requested-sort state toggleSort/setSortOrder ultimately set, without
    // depending on the loader's Future resolving synchronously in this test.
    remote.sortingProperty.set(Vector(RemoteSort("name", ascending = true)))
    val ascending = cursor.collectHtml()
    ascending should include(">up1<")
    ascending should include("ui-table-header-cell-sorted-asc")

    remote.sortingProperty.set(Vector(RemoteSort("name", ascending = false)))
    val descending = cursor.collectHtml()
    descending should include(">down1<")
    descending should include("ui-table-header-cell-sorted-desc")

    Runtime.unmount(root)
  }

  private final case class PageQuery(
      index: Int,
      limit: Int,
      sorting: Vector[RemoteSort] = Vector.empty
  )

  private def remoteMembers(pageSize: Int) = {
    val members = (0 until 20).map(index => s"Member $index")
    RemoteListProperty[String, PageQuery](
      loader = RemoteLoader { query =>
        val sorted = query.sorting.headOption match {
          case Some(sort) if sort.field == "name" && !sort.ascending => members.reverse
          case _                                                     => members
        }
        val page = sorted.slice(query.index, query.index + query.limit)
        val next = query.index + page.length
        Future.successful(
          RemotePage[String, PageQuery](
            items = page,
            offset = Some(query.index),
            nextQuery = Option.when(next < sorted.length)(query.copy(index = next)),
            totalCount = Some(sorted.length),
            hasMore = Some(next < sorted.length)
          )
        )
      },
      initialQuery = PageQuery(0, pageSize),
      sortUpdater = Some((query, sorting) => query.copy(index = 0, sorting = sorting.toVector)),
      rangeQueryUpdater = Some((query, index, limit) => query.copy(index = index, limit = limit))
    )
  }

  private def renderTable(itemsToRender: Seq[String])(
      extra: TableView[String] ?=> Unit
  ): String =
    UiServer.renderToString()(new ElementComponent {
          override val tagName: String                      = "main"
          override def compose(): Unit =
            DslLayer.render(this) {
              tableView[String](ListProperty(itemsToRender*)) {
                column[String, String]("Name") {
                  cell { item => text(item) {} }
                }
                extra
              }
            }
        })

  private def visibleText(html: String): String =
    html.replaceAll("<!--.*?-->", "").replaceAll("<[^>]+>", "")

  private final class MutableTableRoot(itemsProperty: ListProperty[String])
      extends ElementComponent {
    override val tagName: String = "main"

    override def compose(): Unit =
      DslLayer.render(this) {
        tableView[String](itemsProperty) {
          column[String, String]("Name") {
            cell { item => text(item) {} }
          }
        }
      }
  }

  private final class SingleTableRoot(itemsProperty: ListDataSource[String])
      extends ElementComponent {
    override val tagName: String = "main"

    override def compose(): Unit =
      DslLayer.render(this) {
        tableView[String](itemsProperty) {
          column[String, String]("Name") {
            sortable = true
            sortKey = "name"
          }
        }
      }
  }
}
