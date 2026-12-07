package com.anjunar.scalaee.ui.javafx.control

import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.javafx.control.button.Button.button
import com.anjunar.scalaee.ui.javafx.control.container.SplitPane.{bindDividerPosition, splitPane}
import com.anjunar.scalaee.ui.javafx.control.container.TabPane.{RenderMode, bindSelectedTabIndex, onTabClose, onTabCloseRequest, onTabReorder, tabClosable, tabContent, tabItem, tabPane, tabs}
import com.anjunar.scalaee.ui.javafx.control.data.ColumnSort
import com.anjunar.scalaee.ui.javafx.control.data.TableView.{bindColumnOrder, bindColumnWidth, bindCursorIndex, bindSortOrder, bindTextEditing, columnPrefWidth, fixedCellSize, onRowDoubleClick, rowPseudoClass, tableView, textColumn}
import com.anjunar.scalaee.ui.javafx.control.menu.ContextMenu.contextMenu
import com.anjunar.scalaee.ui.javafx.control.menu.Menu.menu
import com.anjunar.scalaee.ui.javafx.control.menu.MenuBar.menuBar
import com.anjunar.scalaee.ui.javafx.control.menu.MenuItem.menuItem
import com.anjunar.scalaee.ui.javafx.control.text.Label.label
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.javafx.fx.FxObservables
import com.anjunar.scalaee.ui.javafx.input.KeyChord
import com.anjunar.scalaee.ui.javafx.layout.VBox
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.{assertCollectable, forceCssAndLayout, runOnFxAndWait}
import java.lang.ref.WeakReference
import javafx.beans.property.{SimpleBooleanProperty, SimpleDoubleProperty, SimpleIntegerProperty, SimpleObjectProperty, SimpleStringProperty}
import javafx.collections.FXCollections
import javafx.css.PseudoClass
import javafx.event.Event
import javafx.scene.control as jfxc
import javafx.scene.shape.Rectangle
import javafx.stage.Stage
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.jdk.CollectionConverters.*

class DesktopShellExtensionsSpec extends AnyFlatSpec with Matchers {

  private final case class RowItem(id: Int, name: String, sizeText: String, marked: Boolean)

  "Action" should "drive both Button and MenuItem with independent graphics and release unmounted controls" in {
    val weakBtn = runOnFxAndWait() {
      val root      = FxRuntime.mountRoot(new VBox)
      given VBox    = root
      val titleProp = new SimpleStringProperty("Copy")
      val enabled   = new SimpleBooleanProperty(true)
      val shortcut  = new SimpleObjectProperty[Option[KeyChord]](Some(KeyChord.unsafeParse("F5")))
      var triggers  = 0

      val act = Action(
        label = titleProp: javafx.beans.value.ObservableValue[String],
        enabled = enabled,
        shortcut = shortcut,
        icon = () => Some(new Rectangle(8, 8))
      ) {
        triggers += 1
      }

      try {
        val btn = button(act)
        val bar = menuBar {
          menu("File") {
            menuItem(act)
          }
        }
        val nativeItem = bar.node.getMenus.getFirst.getItems.getFirst

        btn.node.getText shouldBe "Copy"
        nativeItem.getText shouldBe "Copy"
        (btn.node.getGraphic should not).be(null)
        (nativeItem.getGraphic should not).be(null)
        assert(btn.node.getGraphic ne nativeItem.getGraphic)
        nativeItem.getAccelerator shouldBe KeyChord.unsafeParse("F5").toKeyCombination.get

        btn.node.fire()
        nativeItem.fire()
        triggers shouldBe 2

        enabled.set(false)
        btn.node.isDisable shouldBe true
        nativeItem.isDisable shouldBe true
        act.trigger()
        triggers shouldBe 2

        titleProp.set("Kopieren")
        btn.node.getText shouldBe "Kopieren"
        nativeItem.getText shouldBe "Kopieren"

        val ref = new WeakReference(btn)
        Runtime.unmount(btn)
        titleProp.set("Copy again")
        nativeItem.getText shouldBe "Copy again"
        ref
      } finally Runtime.unmount(root)
    }
    assertCollectable(weakBtn)
  }

  "TableView lightweight columns and external sort" should "render 100,000 unmodifiable rows, sync sort headers, cursor, pseudo-classes, and column layout" in {
    runOnFxAndWait() {
      val root    = new VBox
      given VBox  = root
      val stage   = new Stage
      val mounted = FxRuntime.mountRootStage(stage, "100k table", 700, 400)(root)
      try {
        val backing = FXCollections.observableArrayList[RowItem]()
        val hundredK = (0 until 100000).map { i =>
          RowItem(i, s"entry_$i.txt", s"$i B", marked = i % 2 == 0)
        }
        backing.setAll(hundredK*)
        val unmodifiable = FXCollections.unmodifiableObservableList(backing)

        val sortState   = new SimpleObjectProperty[Seq[ColumnSort]](Seq(ColumnSort("name", descending = false)))
        var sortClicked = Seq.empty[ColumnSort]
        val cursor      = new SimpleIntegerProperty(42)
        val colWidth    = new SimpleDoubleProperty(260.0)
        val colOrder    = new SimpleObjectProperty[Seq[String]](Seq("size", "name"))
        var opened      = Option.empty[RowItem]

        val tv = tableView(unmodifiable) {
          fixedCellSize = 28.0
          bindSortOrder(sortState)(requested => sortClicked = requested)
          rowPseudoClass("marked")(_.marked)
          onRowDoubleClick(item => opened = Some(item))
          textColumn("Name", id = "name", sortable = true)(_.name) {
            bindColumnWidth(colWidth)
          }
          textColumn("Size", id = "size", sortable = true)(_.sizeText) {
            columnPrefWidth(90.0)
          }
          bindColumnOrder(colOrder)
          bindCursorIndex(cursor)
        }

        forceCssAndLayout(root.node)
        tv.node.getItems should be theSameInstanceAs unmodifiable
        tv.node.getItems.size() shouldBe 100000
        tv.detachedChildren shouldBe empty // Zero CellMountHost allocations!

        // Column order applied from model ("size", "name")
        tv.node.getColumns.asScala.map(_.getId).toVector shouldBe Vector("size", "name")
        cursor.get() shouldBe 42
        tv.node.getSelectionModel.getSelectedIndex shouldBe 42

        // Model batch replacement must not clobber the bound cursor index
        val nextRows = (0 until 20).map(i => RowItem(i, s"next_$i", s"$i B", marked = i == 5))
        backing.setAll(nextRows*)
        cursor.set(5)
        tv.node.getSelectionModel.getSelectedIndex shouldBe 5
        cursor.get() shouldBe 5

        forceCssAndLayout(root.node)
        val markedPseudo = PseudoClass.getPseudoClass("marked")
        val rows = tv.node.lookupAll(".table-row-cell").asScala.collect {
          case r: jfxc.TableRow[?] if !r.isEmpty && r.getIndex == 5 => r
        }
        rows.headOption.exists(_.getPseudoClassStates.contains(markedPseudo)) shouldBe true

        // External sort click invokes callback without mutating unmodifiable list
        val sizeCol = tv.node.getColumns.get(0)
        sizeCol.setSortType(jfxc.TableColumn.SortType.DESCENDING)
        tv.node.getSortOrder.setAll(sizeCol)
        tv.node.sort()
        sortClicked shouldBe Seq(ColumnSort("size", descending = true))

        // Programmatic model sort change updates header without echoing into sortClicked
        sortClicked = Seq.empty
        sortState.set(Seq(ColumnSort("name", descending = true)))
        sortClicked shouldBe empty
        tv.node.getSortOrder.getFirst.getId shouldBe "name"
        tv.node.getSortOrder.getFirst.getSortType shouldBe jfxc.TableColumn.SortType.DESCENDING
      } finally Runtime.unmount(mounted)
    }
  }

  "TableView text editing" should "keep an edit open when the list replaces the edited item by the one still requested" in {
    val backing  = FXCollections.observableArrayList[RowItem]()
    val request  = new SimpleObjectProperty[Option[RowItem]](None)
    val finished = scala.collection.mutable.ArrayBuffer.empty[(RowItem, Option[String])]
    def rows(size: String) = (0 until 3).map(i => RowItem(i, s"entry_$i.txt", if i == 1 then size else s"$i B", marked = false))
    def editor(tv: jfxc.TableView[?]): Option[jfxc.TextField] =
      tv.lookupAll(".table-text-editor").asScala.collectFirst { case field: jfxc.TextField => field }

    val (mounted, root, tv) = runOnFxAndWait() {
      val root   = new VBox
      given VBox = root
      val stage  = new Stage
      val mounted = FxRuntime.mountRootStage(stage, "editing", 400, 300)(root)
      backing.setAll(rows("0 B")*)
      val tv = tableView(backing) {
        textColumn("Name", id = "name")(_.name) {
          bindTextEditing(request)((item, text) => {
            finished += item -> text
            request.set(None)
          })
        }
      }
      forceCssAndLayout(root.node)
      request.set(Some(backing.get(1)))
      (mounted, root, tv.node)
    }
    try {
      runOnFxAndWait() {
        forceCssAndLayout(root.node)
        editor(tv).map(_.getText) shouldBe Some("entry_1.txt")
        editor(tv).get.setText("half typed")
      }
      runOnFxAndWait() {
        // A reload: new instances for every row, the edited one with other data, and the caller follows it.
        // JavaFX ends the edit on the change; it must go on with the text typed so far.
        backing.setAll(rows("15 B")*)
        request.set(Some(backing.get(1)))
      }
      runOnFxAndWait() {
        forceCssAndLayout(root.node)
        finished shouldBe empty
        val field = editor(tv).get
        field.getText shouldBe "half typed"
        field.setText("renamed.txt")
        field.fireEvent(new javafx.event.ActionEvent())
        finished.toSeq shouldBe Seq(RowItem(1, "entry_1.txt", "15 B", marked = false) -> Some("renamed.txt"))
      }
      // The virtual flow rebuilds its cells (refresh, layout): the edit stays with its row.
      finished.clear()
      runOnFxAndWait() {
        request.set(Some(backing.get(1)))
      }
      runOnFxAndWait() {
        forceCssAndLayout(root.node)
        val field = editor(tv).get
        field.requestFocus()
        field.setText("still typing")
        tv.refresh()
        forceCssAndLayout(root.node)
      }
      runOnFxAndWait() {
        forceCssAndLayout(root.node)
        finished shouldBe empty
        editor(tv).map(_.getText) shouldBe Some("still typing")
        tv.getScene.getFocusOwner shouldBe editor(tv).get
        editor(tv).get.fireEvent(new javafx.event.ActionEvent())
        finished.toSeq shouldBe Seq(backing.get(1) -> Some("still typing"))
      }
      // A reload that drops the edited item ends the edit as cancelled.
      finished.clear()
      runOnFxAndWait() {
        request.set(Some(backing.get(2)))
      }
      runOnFxAndWait() {
        forceCssAndLayout(root.node)
        editor(tv).map(_.getText) shouldBe Some("entry_2.txt")
        backing.setAll(rows("0 B").take(2)*)
      }
      runOnFxAndWait() {
        forceCssAndLayout(root.node)
        finished.toSeq shouldBe Seq(RowItem(2, "entry_2.txt", "2 B", marked = false) -> None)
        editor(tv) shouldBe empty
      }
      // Escape ends the edit for good, although cancelling moves the focus back to the table.
      finished.clear()
      runOnFxAndWait() {
        request.set(Some(backing.get(0)))
      }
      runOnFxAndWait() {
        forceCssAndLayout(root.node)
        val field = editor(tv).get
        field.requestFocus()
        field.setText("dropped")
        field.fireEvent(new javafx.scene.input.KeyEvent(
          javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", javafx.scene.input.KeyCode.ESCAPE, false, false, false, false
        ))
      }
      runOnFxAndWait() {
        forceCssAndLayout(root.node)
        finished.toSeq shouldBe Seq(RowItem(0, "entry_0.txt", "0 B", marked = false) -> None)
        editor(tv) shouldBe empty
      }
    } finally runOnFxAndWait()(Runtime.unmount(mounted))
  }

  "TabPane from ObservableList and SplitPane divider binding" should "preserve surviving tabs across moves, support veto/contextMenu/reorder, and sync divider position" in {
    runOnFxAndWait() {
      final class TabModel(val id: String, val labelText: String)
      val t1       = new TabModel("a", "Left A")
      val t2       = new TabModel("b", "Left B")
      val t3       = new TabModel("c", "Left C")
      val tabItems = FxObservables.observableList(t1, t2, t3)
      val active   = new SimpleIntegerProperty(1)
      val ratio    = new SimpleDoubleProperty(0.35)

      var allowNativeClose = false
      var delegatedCloses  = Vector.empty[String]
      var reordered        = Vector.empty[(Int, Int)]
      var mounts           = Vector.empty[String]

      val root    = new VBox
      given VBox  = root
      val stage   = new Stage
      val mounted = FxRuntime.mountRootStage(stage, "Tabs & Split", 700, 400)(root)
      try {
        val sp = splitPane {
          bindDividerPosition(ratio)
          val tp = tabPane(tabItems, RenderMode.KeepMounted) {
            bindSelectedTabIndex(active)
            onTabReorder { (from, to) =>
              reordered :+= (from -> to)
              val next  = tabItems.asScala.toBuffer
              val moved = next.remove(from)
              next.insert(to, moved)
              tabItems.setAll(next.toSeq*)
            }
          } { item =>
            tabItem(item.labelText, closable = true) {
              if (item.id == "a") {
                onTabCloseRequest(() => allowNativeClose)
              } else {
                onTabClose(() => delegatedCloses :+= item.id)
              }
              contextMenu {
                menuItem("Close") {}
              }
              tabContent {
                mounts :+= item.id
                label(item.labelText) {}
              }
            }
          }
          com.anjunar.scalaee.ui.javafx.layout.VBox.vbox {
            label("Right pane") {}
          }

          forceCssAndLayout(root.node)
          tp.node.getTabs.size() shouldBe 3
          tp.node.getSelectionModel.getSelectedIndex shouldBe 1
          mounts shouldBe Vector("a", "b", "c")
          (tp.node.getTabs.getFirst.getContextMenu should not).be(null)

          // Veto close on tab "a"
          val closeReqA = new Event(tp.node.getTabs.get(0), tp.node.getTabs.get(0), jfxc.Tab.TAB_CLOSE_REQUEST_EVENT)
          Event.fireEvent(tp.node.getTabs.get(0), closeReqA)
          closeReqA.isConsumed shouldBe true
          tp.node.getTabs.size() shouldBe 3

          // Delegated close on tab "b" consumes native event and notifies model callback
          val closeReqB = new Event(tp.node.getTabs.get(1), tp.node.getTabs.get(1), jfxc.Tab.TAB_CLOSE_REQUEST_EVENT)
          Event.fireEvent(tp.node.getTabs.get(1), closeReqB)
          closeReqB.isConsumed shouldBe true
          delegatedCloses shouldBe Vector("b")

          // Simulate native TabObservableList drag permutation of tab 0 -> 2: surviving tabs must NOT remount!
          val desiredOrder = Vector(tp.node.getTabs.get(1), tp.node.getTabs.get(2), tp.node.getTabs.get(0))
          FXCollections.sort(
            tp.node.getTabs,
            (a: jfxc.Tab, b: jfxc.Tab) => Integer.compare(desiredOrder.indexOf(a), desiredOrder.indexOf(b))
          )
          reordered shouldBe Vector(0 -> 2)
          tp.node.getTabs.asScala.map(_.getText).toVector shouldBe Vector("Left B", "Left C", "Left A")
          mounts shouldBe Vector("a", "b", "c") // Zero remounts!
        }

        forceCssAndLayout(root.node)
        sp.node.getDividers.getFirst.getPosition shouldBe (0.35 +- 0.02)
        sp.node.getDividers.getFirst.setPosition(0.6)
        ratio.get() shouldBe (0.6 +- 0.02)
        ratio.set(0.25)
        sp.node.getDividers.getFirst.getPosition shouldBe (0.25 +- 0.02)
      } finally Runtime.unmount(mounted)
    }
  }
}
