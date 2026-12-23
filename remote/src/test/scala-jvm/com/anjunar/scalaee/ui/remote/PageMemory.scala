package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.control.data.ListDataSource
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView.*
import com.anjunar.scalaee.ui.control.table.{ColumnResizePolicy, TableView}
import com.anjunar.scalaee.ui.html.Anchor.{anchor, href, href_=}
import com.anjunar.scalaee.ui.html.TextComponent.text

import scala.collection.mutable

/** What an open page holds on the server, with a table of five columns: run it by hand (docs/evidence/E-UI28).
  *
  * {{{ remote/Test/runMain com.anjunar.scalaee.ui.remote.PageMemory }}}
  *
  * The number is what is there after a full collection with `Pages` pages more than without; the rows themselves are the
  * same objects for all pages and count for none.
  */
object PageMemory {
  private final val Pages = 60

  private final class Contact(val id: Int, val name: String, val number: String, val town: String, val email: String, val phone: String)

  private val contacts = Vector.tabulate(5000)(n =>
    new Contact(n, s"Anna Schneider $n", f"K-$n%05d", "Hamburg", s"anna.schneider$n@example.org", f"040 555 $n%04d")
  )

  private def table(configure: TableView[Contact] ?=> Unit)(using AbstractComponent): Unit = {
    def field(title: String, width: Double)(content: Contact => AbstractComponent ?=> Unit)(using TableView[Contact]): Unit =
      column[Contact, String](title) {
        prefWidth = width
        minWidth = 80.0
        cell(content)
      }
    val _ = tableView[Contact](ListDataSource.of(ListProperty(contacts*))) {
      rowKey = _.id.toString
      rowHeight = 52.0
      variableRowHeight = true
      columnResizePolicy = ColumnResizePolicy.AllColumns
      configure
      field("Name", 260) { contact => anchor(contact.name) { href = s"/customers/${contact.id}" } }
      field("No.", 110)(contact => text(contact.number) {})
      field("Town", 180)(contact => text(contact.town) {})
      field("E-mail", 240)(contact => text(contact.email) {})
      field("Phone", 160)(contact => text(contact.phone) {})
    }
  }

  /** @param height how high the browser shows the table that scrolls, 0 for one with pages */
  private final class Case(val name: String, val height: Double, configure: TableView[Contact] ?=> Unit) {
    def page: Page = new Page(table(configure))
  }

  private val cases = Seq(
    new Case("a table that scrolls, 5000 rows, 620 pixels high", 620, {}),
    new Case("a table that scrolls, 5000 rows, 1200 pixels high", 1200, {}),
    new Case("a table with pages of 10 rows", 0, { paging = true; pageSize = 10 }),
    new Case("a table with pages of 25 rows", 0, { paging = true; pageSize = 25 }),
    new Case("a table with pages of 50 rows", 0, { paging = true; pageSize = 50 }),
    new Case("a table with pages of 50 rows of one height", 0, { paging = true; pageSize = 50; variableRowHeight = false })
  )

  private def used(): Long = {
    var last = 0L
    (1 to 4).foreach { _ => System.gc(); Thread.sleep(80); last = Runtime.getRuntime.totalMemory - Runtime.getRuntime.freeMemory }
    last
  }

  def main(arguments: Array[String]): Unit = cases.filter(it => arguments.isEmpty || it.name.contains(arguments.mkString(" "))).foreach { it =>
    import it.{height, name}
    // What the browser of one page says, every page hears: their nodes have the same numbers.
    val told = mutable.ArrayBuffer.empty[String]
    val rows = {
      val page = new PlayedPage
      page.open(it.page)
      page.browser.watches.foreach { (number, watch) =>
        if (watch.kind == com.anjunar.scalaee.ui.browser.Watch.Viewport && height > 0) {
          told += page.browser.reports(Seq(number, 980, height, 965, height, -1))
          page.receive(told.last)
        }
      }
      // Until the browser has shown them, a page keeps the batches too.
      told += page.browser.fields()
      "ui-table-row ".r.findAllIn(page.html).size
    }
    def open(): LivePage = {
      val page = new LivePage()
      val _    = page.connect(0)(_ => ())
      page.open(it.page)
      told.foreach(page.receive)
      page
    }
    val warm   = Vector.fill(10)(open())
    warm.foreach(_.close())
    val before = used()
    val classes = if (arguments.isEmpty) null else PageHistogram.now()
    val pages  = Vector.fill(Pages)(open())
    val during = used()
    println(f"$name%-52s $rows%3d rows, ${pages.head.nodeCount}%5d nodes, ${(during - before) / Pages / 1000}%5d KB a page")
    if (classes != null) println(PageHistogram.difference(classes, Pages))
    pages.foreach(_.close())
  }
}
