package com.anjunar.scalaee.ui.control

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.control.datagrid.DataGrid
import com.anjunar.scalaee.ui.control.table.TableView
import com.anjunar.scalaee.ui.control.virtuallist.VirtualListView
import com.anjunar.scalaee.ui.control.virtualized.{CollectionDisplayMode, FixedRowGeometry, ItemGeometry, VirtualizedCollection}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import scala.scalajs.js.Array

/** TableView adds two follow-ups to inherited counters: bumpRemoteState triggers bumpHeaderState,
  * and refreshItemState triggers refreshSelectedItem.
  *
  * Both were lost in the P3-1 consolidation because the base adopted versions from DataGrid and
  * VirtualListView -- only TableView has a header with sorting indicators and selection. Found by a
  * subsequent comparison of all adopted methods with the originals.
  */
class TableViewFollowUpSpec extends AnyFlatSpec with UiSuite with Matchers {

  import com.anjunar.scalaee.ui.control.table.TableColumn.*
  import com.anjunar.scalaee.ui.control.table.TableView.*

  "TableView" should "keep the selected item in sync when the data changes" in {
    val data = ListProperty("a", "b", "c")

    var table: TableView[String] | Null = null
    Runtime.mountRoot(
      new ElementComponent {
        override val tagName: String               = "main"
        override def compose(): Unit =
          DslLayer.render(this) {
            table = tableView[String](data) {
              column[String, String]("Name") {
                cell { item => text(item) {} }
              }
            }
          }
      },
      new SsrRoot(),
      UiServer.environment()
    )

    val control = table.asInstanceOf[TableView[String]]
    control.select(1)
    control.selectedItemProperty.get shouldBe "b"

    // The data changes beneath the selection. Without refreshSelectedItem following refreshItemState,
    // selectedItemProperty would remain "b".
    data.update(1, "y")

    control.selectedItemProperty.get shouldBe "y"
    // A full replacement no longer silently selects an unrelated object at the same index.
    data.setAll(Seq("x", "z"))
    control.selectedIndexProperty.get shouldBe -1
    control.selectedItemProperty.get shouldBe null
  }
}
