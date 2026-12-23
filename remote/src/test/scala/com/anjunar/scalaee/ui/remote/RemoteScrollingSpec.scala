package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.{EventRule, Watch}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.control.data.{ListDataSource, RemoteListProperty, RemoteLoader, RemotePage, RemoteSort}
import com.anjunar.scalaee.ui.control.datagrid.DataGrid
import com.anjunar.scalaee.ui.control.table.{ColumnResizePolicy, TableColumn, TableSelectionMode, TableView}
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView.*
import com.anjunar.scalaee.ui.control.virtualized.VirtualizedCollection
import com.anjunar.scalaee.ui.control.virtuallist.VirtualListView
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.TextComponent.text
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.concurrent.{ExecutionContext, Future}

/** Lists that scroll in the browser and have their rows on the server (ARCHITECTURE 16.7). */
class RemoteScrollingSpec extends AnyFlatSpec with Matchers {

  private def all(component: AbstractComponent): Iterator[AbstractComponent] =
    Iterator(component) ++ component.children.iterator.flatMap(all)

  /** A page with one collection of rows "Member 0." and so on. */
  private final class Shown(show: AbstractComponent ?=> VirtualizedCollection[String]) {
    var control: VirtualizedCollection[String] = null
    val page                                   = new PlayedPage
    page.open(new Page({ control = show }))

    def elements(isIt: ElementComponent => Boolean): Vector[ElementComponent] =
      all(control).collect { case element: ElementComponent if isIt(element) => element }.toVector
    def withClass(name: String): Vector[ElementComponent] = elements(_.attribute("class").exists(_.split(" ").contains(name)))
    def element(name: String): ElementComponent           = withClass(name).head
    def viewport: ElementComponent                        = elements(_.attribute("class").exists(_.endsWith("-viewport"))).filterNot(_.attribute("class").exists(_.contains("header"))).head

    /** The numbers of the rows that the browser has. */
    def rows: Seq[Int]                                    = "Member (\\d+)\\.".r.findAllMatchIn(page.html).map(_.group(1).toInt).toSeq
    def sized(width: Double, height: Double): Unit        = page.tells(viewport, Watch.Viewport, width, height, width, height, -1)

    /** The viewport is `height` high and all its rows are in it; the window shows `seen` of it from `top` on. */
    def grown(height: Double, seen: Double, top: Double): Unit = page.tells(viewport, Watch.Viewport, 600, height, 600, seen, top)
    def scrolls(top: Double, left: Double = 0): Unit      = page.scrolls(viewport, top, left) shouldBe true
  }

  private def members(count: Int): ListProperty[String] = ListProperty((0 until count).map(i => s"Member $i.")*)

  private def table(source: ListDataSource[String])(more: TableView[String] ?=> Unit)(using AbstractComponent): TableView[String] =
    tableView[String](source) {
      more
      column[String, String]("Name") { cell { item => text(item) {} } }
    }

  private val kinds: Seq[(String, Double, ListDataSource[String] => AbstractComponent ?=> VirtualizedCollection[String])] = Seq(
    ("table", 32.0, source => table(source)({})),
    ("list", 44.0, source => VirtualListView.virtualList[String](source) {
      VirtualListView.cellRenderer = (item: String | Null, _: Int) => text(if (item == null) "?" else item.nn) {}
    })
  )

  kinds.foreach { (kind, height, control) =>
    s"A $kind of a remote page" should "scroll in the browser, and have the rows that are seen on the server" in {
      val shown = new Shown(control(ListDataSource.of(members(1000))))
      import shown.*
      page.html should not include "Next"
      rows.head shouldBe 0
      sized(600, 10 * height)
      rows.head shouldBe 0
      rows.last should (be >= 10 and be < 40)

      scrolls(500 * height)
      rows.head should (be > 460 and be <= 500)
      rows.last should (be >= 510 and be < 550)
      rows shouldBe (rows.head to rows.last)

      // The space of all the others is there too, so that the browser's scroll bar is right.
      val spaces = elements(_.attribute("aria-hidden").contains("true")).map(_.host.style("height").get.stripSuffix("px").toDouble)
      spaces should have size 2
      spaces.head shouldBe rows.head * height
      spaces.sum[Double] + rows.size * height shouldBe 1000 * height

      // One further is one row that comes and one that goes.
      scrolls(501 * height)
      page.batches.last.length should be < 2500
      scrolls(1e12)
      rows.last shouldBe 999
      page.errors shouldBe empty
    }

    it should "have the rows that the window shows when it grows with the page" in {
      val shown = new Shown(control(ListDataSource.of(members(1000))))
      import shown.*
      grown(1000 * height, 10 * height, 0)
      rows.head shouldBe 0
      rows.last should (be >= 10 and be < 40)
      grown(1000 * height, 10 * height, 500 * height)
      rows.head should (be > 460 and be <= 500)
      rows.last should (be >= 510 and be < 550)
      // Its own scrolling is none, whatever it tells.
      scrolls(0, 0)
      rows.last should (be >= 510 and be < 550)
      // And then it has a height of its own.
      sized(600, 10 * height)
      rows.head shouldBe 0
      page.errors shouldBe empty
    }

    it should "have the rows of a screen more on either side, of a tall one not all" in {
      val shown = new Shown(control(ListDataSource.of(members(100000))))
      import shown.*
      sized(600, 10 * height)
      rows.last should be >= 20
      scrolls(50000 * height)
      rows.head should (be >= 49960 and be <= 49990)
      rows.last should (be >= 50020 and be <= 50050)
      sized(600, 200 * height)
      rows.last - rows.head should be < 200 + (2 * 800 / height + 60).toInt
      page.errors shouldBe empty
    }

    it should "not take any height for true" in {
      val shown = new Shown(control(ListDataSource.of(members(100000))))
      shown.sized(1e9, 1e12)
      shown.rows.last should be < (8192 / height + 60).toInt
      shown.page.errors shouldBe empty
    }
  }

  "A grid of a remote page" should "scroll in the browser too" in {
    val shown = new Shown(DataGrid.dataGrid[String](ListDataSource.of(members(1000))) {
      DataGrid.itemWidthPx = 100
      DataGrid.itemHeightPx = 100
      DataGrid.gapPx = 0
      DataGrid.cellRenderer = (item: String | Null, _: Int) => text(if (item == null) "?" else item.nn) {}
    })
    import shown.*
    sized(500, 500)
    rows.last should (be >= 24 and be < 80)
    scrolls(10000)
    rows.min should (be > 440 and be <= 500)
    rows.max should (be >= 524 and be < 600)
    page.errors shouldBe empty
  }

  it should "not show all there is to a window without an end" in {
    val shown = new Shown(DataGrid.dataGrid[String](ListDataSource.of(members(100000))) {
      DataGrid.itemWidthPx = 1000
      DataGrid.itemHeightPx = 1000
      DataGrid.gapPx = 0
      DataGrid.cellRenderer = (item: String | Null, _: Int) => text(if (item == null) "?" else item.nn) {}
    })
    shown.sized(1e9, 1e12)
    shown.rows.last should be < 1000
    shown.page.errors shouldBe empty
  }

  "Rows of their own height" should "be measured in the browser" in {
    val shown = new Shown(table(ListDataSource.of(members(1000))) { variableRowHeight = true })
    import shown.*
    sized(600, 320)
    val count = rows.size
    // Twice as high as thought: half as many are seen.
    page.turn(()) // what came with the size
    val measured = withClass("ui-table-row").map(row => page.browser.watching(Watch.Size, row).head)
    measured should have size count
    page.receive(page.browser.reports(measured.map(number => Seq(number.toDouble, 600, 64, 600, 64))*))
    rows.size should be < count
    scrolls(64 * 10)
    rows.head should be <= 10
    rows.last should be >= 15
    val before = elements(_.attribute("aria-hidden").contains("true")).head.host.style("height").get
    before shouldBe s"${rows.head * 64}px"
    page.errors shouldBe empty
  }

  "A table that loads" should "ask for what is seen" in {
    val asked  = mutable.ArrayBuffer.empty[(Int, Int)]
    val source = RemoteListProperty[String, (Int, Int)](
      loader = RemoteLoader { (index, limit) =>
        asked += index -> limit
        Future.successful(RemotePage(
          items = (index until math.min(1000, index + limit)).map(i => s"Member $i."),
          offset = Some(index), nextQuery = None, totalCount = Some(1000), hasMore = Some(index + limit < 1000)
        ))
      },
      initialQuery = (0, 50),
      executionContext = ExecutionContext.parasitic,
      rangeQueryUpdater = Some((_, index, limit) => (index, limit))
    )
    val shown = new Shown(table(source)({}))
    import shown.*
    asked.head shouldBe (0 -> 50)
    asked(1)._1 shouldBe 50 // and not once more what is there
    sized(600, 320)
    val before = asked.size
    scrolls(500 * 32)
    asked.size shouldBe before + 1
    asked.last._1 should (be > 300 and be <= 500)
    rows should contain(500)
    page.html should include("""aria-rowcount="1001"""")
    page.errors shouldBe empty
  }

  it should "begin with the first row of another search, and stay where it is when it asks the same again" in {
    final case class Search(word: String, index: Int = 0, limit: Int = 50, by: Seq[RemoteSort] = Nil)
    var hits   = 1000
    val source = RemoteListProperty[String, Search](
      loader = RemoteLoader { search =>
        val until = math.min(hits, search.index + search.limit)
        Future.successful(RemotePage((search.index until until).map(i => s"Member $i."), Some(search.index), None, Some(hits), Some(until < hits)))
      },
      initialQuery = Search(""),
      executionContext = ExecutionContext.parasitic,
      sortUpdater = Some((search, sorting) => search.copy(by = sorting)),
      rangeQueryUpdater = Some((search, index, limit) => search.copy(index = index, limit = limit))
    )
    val shown = new Shown(table(source)({}))
    import shown.*
    def isAtTheTop = page.commands.contains(Seq(page.idOf(viewport), Protocol.ScrollTop)) // no number is 0
    sized(600, 320)
    scrolls(500 * 32)
    page.turn(source.reload())
    isAtTheTop shouldBe false
    rows should contain(500)

    hits = 40
    page.turn(source.reload(_.copy(word = "a")))
    isAtTheTop shouldBe true
    rows.head shouldBe 0
    // The browser has done it, and somebody scrolls again.
    scrolls(0)
    scrolls(20 * 32)
    page.turn(source.applySorting(Seq(RemoteSort("name", ascending = false))))
    isAtTheTop shouldBe false
    page.errors shouldBe empty
  }

  "A table that pages" should "have a pager only where there is another page" in {
    val rows  = members(8)
    val shown = new Shown(table(ListDataSource.of(rows)) { paging = true; pageSize = 10 })
    shown.page.html should not include "Next"
    shown.page.turn(rows.addAll((8 until 20).map(i => s"Member $i.")))
    shown.page.html should include("Next")
    shown.page.turn(rows.clear())
    shown.page.html should not include "Next"
    shown.page.errors shouldBe empty
  }

  "The server" should "scroll to a row" in {
    val shown = new Shown(table(ListDataSource.of(members(1000)))({}))
    import shown.*
    val view = control.asInstanceOf[TableView[String]]
    // Before the browser has said how large the table is.
    page.turn(view.scrollTo(700))
    sized(600, 320)
    page.commands should contain(Seq(page.idOf(viewport), Protocol.ScrollTop, 701 * 32 - 320))
    rows should contain(700)
    page.turn(view.scrollTo(2))
    page.commands shouldBe Seq(Seq(page.idOf(viewport), Protocol.ScrollTop, 64))
    page.errors shouldBe empty
  }

  it should "leave it to the browser where a row of an unknown height is" in {
    val shown = new Shown(table(ListDataSource.of(members(1000))) { variableRowHeight = true })
    import shown.*
    val view = control.asInstanceOf[TableView[String]]
    sized(600, 320)
    page.turn(view.scrollTo(700))
    page.commands.map(_(1)) shouldBe Seq(Protocol.ScrollTop, Protocol.Reveal)
    val wanted = withClass("ui-table-row").find(_.attribute("aria-rowindex").contains("702")).get
    page.commands.last shouldBe Seq(page.idOf(wanted), Protocol.Reveal)
    // Once only: afterwards the user scrolls.
    scrolls(100 * 32)
    scrolls(695 * 32)
    page.commands shouldBe empty
    page.errors shouldBe empty
  }

  "The keyboard" should "move the focus through the rows" in {
    val shown = new Shown(table(ListDataSource.of(members(1000))) { selectionMode = TableSelectionMode.Multiple })
    import shown.*
    val view = control.asInstanceOf[TableView[String]]
    sized(600, 320)
    page.happens(view, "focusin") shouldBe true
    view.focusModel.focusedIndex shouldBe 0
    page.press(view, "ArrowDown") shouldBe true
    page.isPrevented shouldBe true
    view.focusModel.focusedIndex shouldBe 1
    val active = page.shown(view).attribute("aria-activedescendant").get
    page.html should include(s"""id="$active"""")
    page.press(view, "End") shouldBe true
    view.focusModel.focusedIndex shouldBe 999
    rows should contain(999)
    page.press(view, "a", Protocol.Ctrl) shouldBe true
    page.isPrevented shouldBe true
    view.selectionModel.selectedIndicesProperty.get.size shouldBe 1000
    page.press(view, "a") shouldBe false
    page.press(view, "ArrowUp", Protocol.Alt) shouldBe false
    page.errors shouldBe empty
  }

  it should "leave a click in a field of a row to the field" in {
    var field: ElementComponent = null
    val shown = new Shown(tableView[String](members(3)) {
      column[String, String]("Name") { cell { item => text(item) {} } }
      column[String, String]("Note") { cell { _ => field = Tag.tag("input") {} } }
    })
    import shown.*
    val view = control.asInstanceOf[TableView[String]]
    sized(600, 320)
    page.click(field) shouldBe false
    view.selectionModel.selectedIndicesProperty.get shouldBe empty
    page.click(withClass("ui-table-cell").head) shouldBe true
    view.selectionModel.selectedIndicesProperty.get.toSeq shouldBe Seq(0)
    page.errors shouldBe empty
  }

  "A column" should "be as wide as the browser makes it" in {
    val columns = mutable.ArrayBuffer.empty[TableColumn[String, String]]
    val shown   = new Shown(tableView[String](members(100)) {
      columnResizePolicy = ColumnResizePolicy.Unconstrained
      columns += column[String, String]("Name") { prefWidth = 100; maxWidth = 300; cell { item => text(item) {} } }
      columns += column[String, String]("Note") { prefWidth = 100; resizable = false; cell { _ => text("-") {} } }
    })
    import shown.*
    sized(600, 320)
    val header              = element("ui-table-header-content")
    def width(n: Int)       = page.shown(control).style(s"--ui-w$n").get
    val cells               = page.html.split("ui-table-cell ").length
    Seq(width(1), width(2)) shouldBe Seq("100px", "100px")
    page.tells(header, Watch.Columns, 1, 0, 180)
    columns.head.width shouldBe 180
    width(1) shouldBe "180px"
    // One style, not one for each cell.
    page.batches.last.length should be < 120
    page.tells(header, Watch.Columns, 1, 0, 900)
    width(1) shouldBe "300px"
    page.tells(header, Watch.Columns, 2, 0, 900)
    page.tells(header, Watch.Columns, 7, 0, 900)
    page.tells(header, Watch.Columns, 1, 0, -5)
    columns(1).width shouldBe 100
    page.html.split("ui-table-cell ").length shouldBe cells
    page.errors shouldBe empty
  }

  it should "go where the browser puts it" in {
    val shown = new Shown(tableView[String](members(3)) {
      Seq("A", "B", "C").foreach(name => column[String, String](name) { cell { item => text(item) {} } })
    })
    import shown.*
    sized(600, 320)
    val header = element("ui-table-header-content")
    val view = control.asInstanceOf[TableView[String]]
    def order  = view.visibleLeafColumns.get.map(_.text).mkString
    page.tells(header, Watch.Columns, 1, 1, 3)
    order shouldBe "BCA"
    page.tells(header, Watch.Columns, 1, 1, 0)
    order shouldBe "ABC"
    page.tells(header, Watch.Columns, 2, 1, 99) // there is no such place
    order shouldBe "ABC"
    val handle = withClass("ui-table-header-cell").head
    page.press(handle, "ArrowRight", Protocol.Alt | Protocol.Shift) shouldBe true
    order shouldBe "BAC"
    page.errors shouldBe empty
  }

  it should "be as wide as what is in it" in {
    val shown = new Shown(table(ListDataSource.of(members(3)))({}))
    import shown.*
    sized(600, 320)
    val view = control.asInstanceOf[TableView[String]]
    val column = view.visibleLeafColumns.get.head
    val handle = withClass("ui-table-column-resize-handle").head
    page.happens(handle, "dblclick", 0, 0, 1, 2) shouldBe true
    page.browser.watching(Watch.NaturalWidth, view) should have size 1
    page.tells(view, Watch.NaturalWidth, 222)
    column.width shouldBe 222
    page.browser.watching(Watch.NaturalWidth, view) shouldBe empty
    page.errors shouldBe empty
  }
}
