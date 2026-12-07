package com.anjunar.scalaee.ui.javafx.control

import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.javafx.control.ControlDsl.{content, newToggleGroup, toggleGroup}
import com.anjunar.scalaee.ui.javafx.control.button.RadioButton.radioButton
import com.anjunar.scalaee.ui.javafx.control.dialog.Alert.alert as showAlert
import com.anjunar.scalaee.ui.javafx.control.dialog.DialogPane.{dialogPane, header}
import com.anjunar.scalaee.ui.javafx.control.menu.CheckMenuItem.checkMenuItem
import com.anjunar.scalaee.ui.javafx.control.menu.ContextMenu.contextMenu
import com.anjunar.scalaee.ui.javafx.control.menu.CustomMenuItem.customMenuItem
import com.anjunar.scalaee.ui.javafx.control.menu.Menu.menu
import com.anjunar.scalaee.ui.javafx.control.menu.MenuBar.menuBar
import com.anjunar.scalaee.ui.javafx.control.menu.MenuItem.{menuItem, onMenuAction}
import com.anjunar.scalaee.ui.javafx.control.menu.RadioMenuItem.radioMenuItem
import com.anjunar.scalaee.ui.javafx.control.text.Label.label
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.javafx.layout.VBox
import com.anjunar.scalaee.ui.javafx.stage.SceneComponent
import com.anjunar.scalaee.ui.javafx.statement.Condition.when
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.{assertCollectable, runOnFxAndWait}
import java.lang.ref.WeakReference
import javafx.beans.property.SimpleBooleanProperty
import javafx.scene.control.Alert.AlertType
import javafx.stage.Stage
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class MenuAndDialogSpec extends AnyFlatSpec with Matchers {

  "Menus" should "keep conditional non-Node children ordered and clean up actions and toggle membership" in {
    runOnFxAndWait() {
      val root   = FxRuntime.mountRoot(new VBox)
      given VBox = root
      try {
        val group   = newToggleGroup()
        val visible = new SimpleBooleanProperty(false)
        var calls   = 0

        val bar = menuBar {
          menu("Settings") {
            when(visible) {
              menuItem("Dynamic") { onMenuAction(_ => calls += 1) }
            }
            radioMenuItem("Choice") { toggleGroup = group }
            customMenuItem() { content { label("Custom") {} } }
          }
        }
        val items = bar.node.getMenus.getFirst.getItems
        items.getFirst.getText shouldBe "Choice"
        visible.set(true)
        val dynamic = items.getFirst
        dynamic.getText shouldBe "Dynamic"
        dynamic.fire()
        calls shouldBe 1
        visible.set(false)
        dynamic.fire()
        calls shouldBe 1
        items.getFirst.getText shouldBe "Choice"

        val radio = radioButton("Radio") {
          toggleGroup = group
          contextMenu { menuItem("Action") {} }
        }
        val nativeRadio = radio.node
        nativeRadio.getContextMenu.getItems.size() shouldBe 1
        group.getToggles.size() shouldBe 2
        Runtime.unmount(radio)
        nativeRadio.getContextMenu shouldBe null
        group.getToggles.size() shouldBe 1
        Runtime.unmount(bar)
        group.getToggles.size() shouldBe 0
      } finally Runtime.unmount(root)
    }
  }

  "Check menu items with an action" should "show the application's state, not the click" in {
    runOnFxAndWait() {
      val root   = FxRuntime.mountRoot(new VBox)
      given VBox = root
      try {
        val hidden = new javafx.beans.property.SimpleObjectProperty[Boolean](false)
        val toggle = Action("Hidden files")(hidden.set(!hidden.get))
        val ignore = Action("Locked")(())
        val bar = menuBar {
          menu("View") {
            checkMenuItem(toggle, hidden)
            checkMenuItem(ignore, hidden)
          }
        }
        val items  = bar.node.getMenus.getFirst.getItems
        val first  = items.get(0).asInstanceOf[javafx.scene.control.CheckMenuItem]
        val second = items.get(1).asInstanceOf[javafx.scene.control.CheckMenuItem]
        first.getText shouldBe "Hidden files"
        first.isSelected shouldBe false

        first.setSelected(true) // what a click does before the action event
        first.fire()
        hidden.get shouldBe true
        first.isSelected shouldBe true
        second.isSelected shouldBe true

        second.setSelected(false)
        second.fire()
        hidden.get shouldBe true
        second.isSelected shouldBe true

        Runtime.unmount(bar)
        hidden.set(false)
        first.isSelected shouldBe true
      } finally Runtime.unmount(root)
    }
  }

  "Dialogs" should "inherit live stylesheets, preserve dismissal events and release their pane and owner" in {
    val refs = runOnFxAndWait() {
      val root   = new VBox
      given VBox = root
      val stage  = new Stage
      val owner  = FxRuntime.mountRootStage(stage, "Dialog owner", show = false)(root)
      try {
        val scene = SceneComponent.enclosing(root).get
        val css   = getClass.getResource("dialog-test.css").toExternalForm
        scene.stylesheetsProperty.add(css)
        var received  = 0
        val component = showAlert(AlertType.INFORMATION, "Dialog", show = false) { dlg ?=>
          dlg.onResult(_ => received += 1)
          dialogPane {
            header { label("Header") {} }
            content { label("Content") {} }
          }
        }
        val dialog = component.native
        val pane   = dialog.getDialogPane
        dialog.getOwner shouldBe stage
        pane.getStylesheets.getFirst shouldBe css
        pane.getHeader should not be null
        pane.getContent should not be null
        scene.stylesheetsProperty.clear()
        pane.getStylesheets.isEmpty shouldBe true

        dialog.show()
        dialog.isShowing shouldBe true
        dialog.close()
        received shouldBe 1
        component.isDisposed shouldBe true
        pane.getContent shouldBe null
        pane.getHeader shouldBe null
        root.detachedChildren shouldBe empty

        val forced       = showAlert(AlertType.INFORMATION, "Forced") {}
        val nativeForced = forced.native
        nativeForced.setOnCloseRequest(_.consume())
        nativeForced.isShowing shouldBe true
        Runtime.unmount(owner)
        nativeForced.isShowing shouldBe false
        (new WeakReference(component), new WeakReference(forced), new WeakReference(root))
      } finally Runtime.unmount(owner)
    }
    assertCollectable(refs._1, refs._2, refs._3)
  }
}
