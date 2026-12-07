package com.anjunar.scalaee.ui.javafx.control.data

import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.javafx.control.data.ListView.listView
import com.anjunar.scalaee.ui.javafx.control.data.SelectionDsl.bindSelectedItem
import com.anjunar.scalaee.ui.javafx.layout.VBox
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.runOnFxAndWait
import javafx.beans.property.SimpleObjectProperty
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** ARCHITECTURE 13.2: a list holder reaches a ListView through Property's bridge, which delivers a `Moved` step as a
  * removal and an addition, since JavaFX has no move. The row keeps its selection all the same, and so does a bound
  * selection.
  */
class SelectionMoveSpec extends AnyFlatSpec with Matchers {

  "A ListView over a list holder" should "keep the selection of a row that moves, and of rows that are permuted" in {
    runOnFxAndWait() {
      val root   = FxRuntime.mountRoot(new VBox)
      given VBox = root
      try {
        val items  = ListProperty("a", "b", "c", "d")
        val chosen = new SimpleObjectProperty[Option[String]](None)
        val view   = listView(items) { bindSelectedItem[ListView[String], String](chosen) }
        val model  = view.node.getSelectionModel

        chosen.set(Some("c"))
        model.getSelectedItem shouldBe "c"

        items.move(2, 0)
        view.node.getItems.toArray.toSeq shouldBe Seq("c", "a", "b", "d")
        (model.getSelectedItem, model.getSelectedIndex, chosen.get) shouldBe (("c", 0, Some("c")))

        items.move(0, 3)
        (model.getSelectedItem, model.getSelectedIndex, chosen.get) shouldBe (("c", 3, Some("c")))

        items.sortInPlace()
        view.node.getItems.toArray.toSeq shouldBe Seq("a", "b", "c", "d")
        (model.getSelectedItem, model.getSelectedIndex, chosen.get) shouldBe (("c", 2, Some("c")))

        items.removeAt(0)
        (model.getSelectedItem, model.getSelectedIndex, chosen.get) shouldBe (("c", 1, Some("c")))
      } finally Runtime.unmount(root)
    }
  }
}
