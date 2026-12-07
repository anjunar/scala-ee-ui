package com.anjunar.scalaee.ui.javafx.control

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.javafx.control.data.ListView.listView
import com.anjunar.scalaee.ui.javafx.control.data.SelectionDsl.{selectedItem, selectedItemProperty, selectedItems, selectionMode}
import com.anjunar.scalaee.ui.javafx.control.data.TableView.{column, columnBound, tableView}
import com.anjunar.scalaee.ui.javafx.control.data.TreeItem.{treeItem, treeRoot}
import com.anjunar.scalaee.ui.javafx.control.data.TreeTableView.{treeTableColumnBound, treeTableView}
import com.anjunar.scalaee.ui.javafx.control.data.TreeView.treeView
import com.anjunar.scalaee.ui.javafx.control.text.Label.label
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.component.UiEnvironment
import com.anjunar.scalaee.ui.javafx.fx.{FxEnvironment, FxObservables}
import com.anjunar.scalaee.ui.testkit.ManualDispatcher
import com.anjunar.scalaee.ui.javafx.layout.VBox
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.{assertCollectable, forceCssAndLayout, runOnFxAndWait}
import java.lang.ref.WeakReference
import javafx.beans.property.Property
import javafx.collections.transformation.FilteredList
import javafx.scene.control.SelectionMode
import javafx.stage.Stage
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class DataControlsSpec extends AnyFlatSpec with Matchers {

  private case class Book(title: String, year: Int)

  "TableView" should "sort a filtered projection without reordering its source and expose selection" in {
    runOnFxAndWait() {
      val root   = FxRuntime.mountRoot(new VBox)
      given VBox = root
      try {
        val later                             = Book("Later", 2024)
        val earlier                           = Book("Earlier", 2020)
        val books                             = FxObservables.observableList(later, earlier)
        var selection: Property[Option[Book]] = null
        val component                         = tableView(new FilteredList(books)) {
          column("Title") { book => label(book.title) {} }
          columnBound("Year", sortBy = (book: Book) => book.year) { row =>
            label(row.map(_.year.toString)) {}
          }
          selectionMode = SelectionMode.MULTIPLE
          selection = selectedItemProperty
          selectedItem.getValue shouldBe None
          selectedItems.isEmpty shouldBe true
        }
        val table = component.node
        val title = table.getColumns.get(0)
        val year  = table.getColumns.get(1)
        title.isSortable shouldBe false
        year.isSortable shouldBe true
        table.getSortOrder.add(year)
        table.getItems.getFirst shouldBe earlier
        books.getFirst shouldBe later

        selection.setValue(Some(later))
        table.getSelectionModel.getSelectedItem shouldBe later
        table.getSelectionModel.select(earlier)
        selection.getValue shouldBe Some(earlier)
        selection.setValue(None)
        table.getSelectionModel.getSelectedItem shouldBe null

        val projection =
          table.getItems.asInstanceOf[javafx.collections.transformation.SortedList[Book]]
        Runtime.unmount(component)
        projection.comparatorProperty().isBound shouldBe false
      } finally Runtime.unmount(root)
    }
  }

  "Virtualized list cells" should "recycle their graphics in both modes and release obsolete content after refresh" in {
    val (mounted, stale) = runOnFxAndWait() {
      val root          = new VBox
      given VBox        = root
      val stage         = new Stage
      // scala-jfx's scheduler was a given; it is the tree's dispatcher (6.6), the manual one the test kit's (10.1).
      val scheduler     = new ManualDispatcher()
      val environment   = new UiEnvironment(scheduler, FxEnvironment.defaultErrors)
      val mounted       = FxRuntime.mountRootStage(stage, "Cell lifecycle", 500, 300, environment = environment)(root)
      try {
        val initial = FxObservables.observableList(Book("First", 1))
        var binds   = 0
        val bound   = listView(initial) { view ?=>
          view.bindCells { row =>
            binds += 1
            label(row.map(_.title)) {}
          }
        }
        var renders     = 0
        val declarative = listView(initial) { view ?=>
          view.renderCells { row =>
            renders += 1
            label(row.title) {}
          }
        }

        def slots(view: AbstractComponent) = view.detachedChildren.flatMap(_.detachedChildren)

        forceCssAndLayout(root.node)
        scheduler.runPending()
        val priorBound       = slots(bound).head.children.head
        val priorDeclarative = slots(declarative).head.children.head
        val count            = binds
        val renderCount      = renders
        initial.set(0, Book("Second", 2))
        forceCssAndLayout(root.node)
        scheduler.runPending()
        slots(bound).head.children.head shouldBe priorBound
        priorDeclarative.isDisposed shouldBe true
        binds shouldBe count
        renders should be > renderCount

        // A refresh may retain the cells and add a measurement cell on its first layout.
        bound.node.refresh()
        forceCssAndLayout(root.node)
        scheduler.runPending()
        val live = slots(bound).size
        for (_ <- 0 until 8) {
          bound.node.refresh()
          forceCssAndLayout(root.node)
          scheduler.runPending()
          slots(bound).size shouldBe live
        }

        val retired = slots(bound).map(_.children.head)
        val holding = FxRuntime.mountRoot(new VBox, environment)
        try {
          Runtime.move(bound, holding, 0)
          scheduler.runPending()
          retired.forall(_.isDisposed) shouldBe true
          slots(bound) shouldBe empty

          Runtime.move(bound, root, 0)
          forceCssAndLayout(root.node)
          scheduler.runPending()
          slots(bound).nonEmpty shouldBe true
          (mounted, retired.map(new WeakReference[AbstractComponent](_)))
        } finally Runtime.unmount(holding)
      } catch {
        case error: Throwable =>
          Runtime.unmount(mounted)
          throw error
      }
    }
    try assertCollectable(stale*)
    finally runOnFxAndWait() { Runtime.unmount(mounted) }
  }

  "Tree controls" should "mount typed native tree items and render a bound tree table column" in {
    runOnFxAndWait() {
      val root    = new VBox
      given VBox  = root
      val mounted = FxRuntime.mountRootStage(new Stage, "Tree controls", 480, 300)(root)
      try {
        val tree = treeView[Book]() { view ?=>
          treeRoot {
            treeItem(Book("Parent", 2025)) {
              treeItem(Book("Leaf", 2026))()
            }
          }
          view.bindCells(row => label(row.map(_.title)) {})
        }
        tree.node.getRoot.getChildren.getFirst.getValue.title shouldBe "Leaf"

        val table = treeTableView[Book]() {
          treeRoot { treeItem(Book("Root", 2026))() }
          treeTableColumnBound("Title") { row => label(row.map(_.title)) {} }
        }
        forceCssAndLayout(root.node)
        table.node.getColumns.getFirst.isSortable shouldBe false
        table.node.getRoot.getValue.title shouldBe "Root"
        table.detachedChildren.nonEmpty shouldBe true
      } finally Runtime.unmount(mounted)
    }
  }
}
