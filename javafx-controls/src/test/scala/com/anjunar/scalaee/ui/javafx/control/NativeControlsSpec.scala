package com.anjunar.scalaee.ui.javafx.control

import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.javafx.control.ControlDsl.{bindOptionValue, graphic, items, tooltipText}
import com.anjunar.scalaee.ui.javafx.control.container.Accordion.accordion
import com.anjunar.scalaee.ui.javafx.control.container.Pagination.{pageFactory, pagination}
import com.anjunar.scalaee.ui.javafx.control.container.ScrollPane.scrollPane
import com.anjunar.scalaee.ui.javafx.control.container.TabPane.{RenderMode, tab, tabPane}
import com.anjunar.scalaee.ui.javafx.control.container.TitledPane.titledPane
import com.anjunar.scalaee.ui.javafx.control.input.ComboBox.comboBox
import com.anjunar.scalaee.ui.javafx.control.input.Tooltip.tooltip
import com.anjunar.scalaee.ui.javafx.control.text.Label.label
import com.anjunar.scalaee.ui.dsl.DslLayer.renderInto
import com.anjunar.scalaee.ui.javafx.layout.VBox
import com.anjunar.scalaee.ui.javafx.statement.Condition.when
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.runOnFxAndWait
import javafx.beans.property.{SimpleBooleanProperty, SimpleObjectProperty}
import javafx.collections.FXCollections
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class NativeControlsSpec extends AnyFlatSpec with Matchers {

  for (mode <- RenderMode.values) {
    "TabPane" should s"honor the $mode content lifecycle" in {
      runOnFxAndWait() {
        val root   = FxRuntime.mountRoot(new VBox)
        given VBox = root
        try {
          val showSecond = new SimpleBooleanProperty(true)
          var builds     = 0
          val pane       = tabPane(mode) {
            tab("First") { label("First content") {} }
            when(showSecond) {
              tab("Second") {
                builds += 1
                label("Second content") {}
              }
            }
          }
          val tabs         = pane.node.getTabs
          val first        = tabs.get(0)
          val second       = tabs.get(1)
          val firstContent = first.getContent
          firstContent should not be null
          (second.getContent != null) shouldBe (mode == RenderMode.KeepMounted)

          pane.node.getSelectionModel.select(second)
          val secondContent = second.getContent
          secondContent should not be null
          (first.getContent == null) shouldBe (mode == RenderMode.ActiveOnly)

          pane.node.getSelectionModel.select(first)
          (first.getContent eq firstContent) shouldBe (mode != RenderMode.ActiveOnly)
          if (mode == RenderMode.ActiveOnly) second.getContent shouldBe null
          else second.getContent shouldBe secondContent

          pane.node.getSelectionModel.select(second)
          builds shouldBe (if (mode == RenderMode.ActiveOnly) 2 else 1)
          showSecond.set(false)
          tabs.size shouldBe 1
          second.getContent shouldBe null
          first.getContent should not be null

          Runtime.unmount(pane)
          first.getContent shouldBe null
        } finally Runtime.unmount(root)
      }
    }
  }

  "Container controls" should "enforce native child types and single occupancy" in {
    runOnFxAndWait() {
      val root   = FxRuntime.mountRoot(new VBox)
      given VBox = root
      try {
        val scroll = scrollPane()
        val a      = label("First") {}(using scroll, summon)
        intercept[IllegalStateException] { renderInto(scroll) { label("Second") {} } }
        scroll.node.getContent shouldBe a.node
        Runtime.unmount(a)
        scroll.node.getContent shouldBe null

        val acc   = accordion()
        val title = titledPane("Title") { label("Content") {} }(using acc, summon)
        intercept[IllegalArgumentException] { renderInto(acc) { label("Wrong child") {} } }
        acc.node.getPanes.get(0) shouldBe title.node
        Runtime.unmount(title)
        acc.node.getPanes.isEmpty shouldBe true
      } finally Runtime.unmount(root)
    }
  }

  "Tooltip" should "dispose its detached graphic and reactive text with the owner" in {
    runOnFxAndWait() {
      val root   = FxRuntime.mountRoot(new VBox)
      given VBox = root
      try {
        val caption      = new SimpleObjectProperty("Initial")
        val owner        = label("Owner") {}
        val tipComponent =
          tooltip(caption) { graphic { label("Graphic") {} } }(using owner)(using summon, summon)
        val tip = tipComponent.tooltip
        owner.detachedChildren shouldBe Seq(tipComponent)
        owner.node.getTooltip shouldBe tip
        tip.getGraphic should not be null
        caption.set("Updated")
        tip.getText shouldBe "Updated"
        Runtime.unmount(owner)
        tipComponent.isDisposed shouldBe true
        tip.getGraphic shouldBe null
        caption.set("After disposal")
        tip.getText shouldBe "Updated"
      } finally Runtime.unmount(root)
    }
  }

  "bindOptionValue" should "synchronize both directions and remove the listeners on unmount" in {
    runOnFxAndWait() {
      val root   = FxRuntime.mountRoot(new VBox)
      given VBox = root
      try {
        val model = new SimpleObjectProperty[Option[String]](Some("A"))
        val combo = comboBox(FXCollections.observableArrayList("A", "B")) { bindOptionValue(model) }
        val node  = combo.node
        node.getValue shouldBe "A"
        model.set(None)
        node.getValue shouldBe null
        node.setValue("B")
        model.get shouldBe Some("B")
        Runtime.unmount(combo)
        model.set(Some("A"))
        node.getValue shouldBe "B"
        node.setValue(null)
        model.get shouldBe Some("A")
      } finally Runtime.unmount(root)
    }
  }

  "Control capabilities" should "keep generic access on the innermost component" in {
    assertDoesNotCompile("""
      import com.anjunar.scalaee.ui.javafx.control.ControlDsl.items
      import com.anjunar.scalaee.ui.javafx.control.input.ComboBox.comboBox
      import com.anjunar.scalaee.ui.component.AbstractComponent
      def mount(using AbstractComponent): Unit =
        comboBox[String]() {
          comboBox[Int]() {
            items = Seq("belongs to the outer combo box")
          }
        }
    """)

    runOnFxAndWait() {
      val root   = FxRuntime.mountRoot(new VBox)
      given VBox = root
      try {
        comboBox[Int]() {
          items = Seq(1, 2)
          ControlDsl.value = Some(2)
          ControlDsl.value shouldBe Some(2)
          tooltipText = "Initial"
          tooltipText = "Updated"
          tooltipText shouldBe "Updated"
          ControlDsl.value = Option.empty[Int]
          ControlDsl.value shouldBe None
        }
      } finally Runtime.unmount(root)
    }
  }

  "Pagination" should "replace pages and clear the mounted factory when removed" in {
    runOnFxAndWait() {
      val root   = FxRuntime.mountRoot(new VBox)
      given VBox = root
      try {
        val pages = pagination(pageCount = 2) {
          pageFactory(index => label(s"Page $index") {})
        }
        val node    = pages.node
        val factory = node.getPageFactory
        factory.call(0) should not be null
        val previous = pages.detachedChildren.head
        factory.call(1) should not be null
        previous.isDisposed shouldBe true
        pages.detachedChildren should have size 1
        Runtime.unmount(pages)
        node.getPageFactory shouldBe null
      } finally Runtime.unmount(root)
    }
  }
}
