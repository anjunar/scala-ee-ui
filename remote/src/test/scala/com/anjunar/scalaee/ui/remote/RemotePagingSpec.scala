package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.{RequestContext, RequestHeaders, UriComponent}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.control.data.{ListDataSource, RemoteListProperty, RemoteLoader, RemotePage}
import com.anjunar.scalaee.ui.control.datagrid.DataGrid
import com.anjunar.scalaee.ui.control.table.TableColumn.*
import com.anjunar.scalaee.ui.control.table.TableView
import com.anjunar.scalaee.ui.control.table.TableView.*
import com.anjunar.scalaee.ui.control.virtualized.VirtualizedCollection
import com.anjunar.scalaee.ui.control.virtuallist.VirtualListView
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.Runtime
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.concurrent.{ExecutionContext, Promise}

/** Lists that turn their pages on the server, where nothing is measured (ARCHITECTURE 16.2). */
class RemotePagingSpec extends AnyFlatSpec with Matchers {

  /** A list of a hundred that loads by the range, each request when the test says so. */
  private final class Members {
    val requests = mutable.ArrayBuffer.empty[(Int, Int, Promise[RemotePage[String, (Int, Int)]])]
    val source   = RemoteListProperty[String, (Int, Int)](
      loader = RemoteLoader { (index, limit) =>
        val answer = Promise[RemotePage[String, (Int, Int)]]()
        requests += ((index, limit, answer))
        answer.future
      },
      initialQuery = (0, 10),
      executionContext = ExecutionContext.parasitic,
      rangeQueryUpdater = Some((_, index, limit) => (index, limit))
    )

    def answer(prefix: String = "Member"): Unit = {
      val (index, limit, promise) = requests.last
      val _ = promise.success(
        RemotePage(
          items = (index until math.min(100, index + limit)).map(i => s"$prefix $i."),
          offset = Some(index),
          nextQuery = None,
          totalCount = Some(100),
          hasMore = Some(index + limit < 100)
        )
      )
    }
    def asked: Seq[Int] = requests.map(_._1).toSeq
  }

  private val kinds: Seq[(String, ListDataSource[String] => AbstractComponent ?=> VirtualizedCollection[String])] = Seq(
    "table" -> (source =>
      TableView.tableView[String](source) {
        summon[TableView[String]].pageSizeProperty.set(10)
        paging = true
        column[String, String]("Name") { cell { item => text(item) {} } }
      }
    ),
    "list" -> (source =>
      VirtualListView.virtualList[String](source) {
        summon[VirtualListView[String]].pageSizeProperty.set(10)
        VirtualListView.paging = true
        VirtualListView.cellRenderer = (item: String | Null, _: Int) => text(if (item == null) "?" else item.nn) {}
      }
    ),
    "grid" -> (source =>
      DataGrid.dataGrid[String](source) {
        summon[DataGrid[String]].pageSizeProperty.set(10)
        DataGrid.paging = true
        DataGrid.cellRenderer = (item: String | Null, _: Int) => text(if (item == null) "?" else item.nn) {}
      }
    )
  )

  private def link(root: AbstractComponent, label: String): ElementComponent = {
    def all(component: AbstractComponent): Iterator[AbstractComponent] =
      Iterator(component) ++ component.children.iterator.flatMap(all)
    all(root).collectFirst {
      case element: ElementComponent if element.tagName == "a" && element.attribute("role").contains("button") &&
            element.children.exists { case t: com.anjunar.scalaee.ui.html.TextComponent => t.getText == label; case _ => false } =>
        element
    }.get
  }

  kinds.foreach { (kind, control) =>
    s"A $kind of a remote page" should "turn its pages by the footer, by its index and by its size" in {
      val page                                   = new PlayedPage
      val members                                = new Members
      var list: VirtualizedCollection[String]    = null
      val root                                   = page.open(new Page({ list = control(members.source) }))
      def showsOnly(first: Int, last: Int): Unit = {
        page.html should include(s"Member $first.")
        page.html should include(s"Member $last.")
        page.html should not include s"Member ${first - 1}."
        page.html should not include s"Member ${last + 1}."
      }

      members.asked shouldBe Seq(0)
      page.turn(members.answer())
      showsOnly(0, 9)
      page.html should include regex "height: [1-9]"

      page.click(link(root, "Next"))
      members.asked shouldBe Seq(0, 10)
      page.turn(members.answer())
      showsOnly(10, 19)

      // As an application turns it: what no footer was pressed for loads as well.
      page.turn(list.pageIndexProperty.set(5))
      members.asked shouldBe Seq(0, 10, 50)
      page.turn(members.answer())
      showsOnly(50, 59)
      page.html should include("Page 6 of 10")

      page.click(link(root, "Previous"))
      members.asked shouldBe Seq(0, 10, 50, 40)
      page.turn(members.answer())
      showsOnly(40, 49)

      // A page that is there is not asked for again.
      page.turn(list.pageIndexProperty.set(1))
      members.requests should have size 4
      showsOnly(10, 19)

      page.turn { list.pageIndexProperty.set(0); list.pageSizeProperty.set(25) }
      members.requests should have size 5
      page.turn(members.answer())
      showsOnly(0, 24)
      page.errors shouldBe empty
      page.turn(Runtime.unmount(root))
    }
  }

  "A crawlable table" should "turn its pages too, whatever window a crawler would see" in {
    val page                    = new PlayedPage
    var table: TableView[String] = null
    page.open(new ElementComponent {
      val tagName                  = "main"
      override def compose(): Unit = {
        val cookie = s"ui-crawl-members=${UriComponent.encode("20:10:")}"
        RequestContext.provide(RequestContext(RequestHeaders(Map("cookie" -> Vector(cookie)))))(using this)
        com.anjunar.scalaee.ui.dsl.DslLayer.render(this) {
          table = tableView[String](ListProperty((0 until 100).map(i => s"Member $i.")*)) {
            crawlable = true
            crawlId = "members"
            paging = true
            column[String, String]("Name") { cell { item => text(item) {} } }
          }
        }
      }
    })
    page.turn { table.pageSizeProperty.set(10); table.pageIndexProperty.set(3) }
    page.html should include("Member 30.")
    page.html should not include "Member 20."
    page.turn(table.pageIndexProperty.set(4))
    page.html should include("Member 40.")
    page.html should not include "Member 30."
  }
}
