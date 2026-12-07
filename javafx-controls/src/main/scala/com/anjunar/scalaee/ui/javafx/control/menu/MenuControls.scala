package com.anjunar.scalaee.ui.javafx.control.menu

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.property.javafx.asObservable
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.control.*
import com.anjunar.scalaee.ui.javafx.fx.FxThreadGuard
import com.anjunar.scalaee.ui.javafx.input.KeyChord
import javafx.beans.property.{BooleanProperty, Property}
import javafx.beans.value.ObservableValue
import javafx.collections.ObservableList
import javafx.event.{ActionEvent, EventHandler}
import javafx.scene.{Node, control as jfxc}
import javafx.util.Subscription
import scala.reflect.{ClassTag, classTag}

private[menu] trait MenuItemHost extends NativeListHost[jfxc.MenuItem] { self: AbstractComponent =>
  override protected final def childType: ClassTag[jfxc.MenuItem] = classTag[jfxc.MenuItem]
}

class MenuBar extends ControlComponent[jfxc.MenuBar] with NativeListHost[jfxc.Menu] {
  override protected def createNode(): jfxc.MenuBar                = new jfxc.MenuBar()
  override protected def childType: ClassTag[jfxc.Menu]            = classTag[jfxc.Menu]
  override protected def nativeChildren: ObservableList[jfxc.Menu] = {
    val bar = node
    FxThreadGuard.checkNodeMutation(bar, "MenuBar.menus")
    bar.getMenus
  }
}

object MenuBar {
  def menuBar(body: MenuBar ?=> Unit = ())(using AbstractComponent): MenuBar =
    DslLayer.child(new MenuBar)(body)
}

abstract class MenuItemComponent[A <: jfxc.MenuItem]
    extends NativeComponent[A]
    with HasText
    with HasGraphicSlot {
  final def menuItemNode: jfxc.MenuItem = native

  override private[ui] def getTextValue: String              = Option(native.getText).getOrElse("")
  override private[ui] def setTextValue(value: String): Unit = native.setText(value)
  override private[ui] def graphicProperty: Property[Node]   = native.graphicProperty()
}

private[menu] object MenuFactories {
  def labeled[A <: AbstractComponent & HasText, T](component: A, title: T)(
      body: A ?=> Unit
  )(using AbstractComponent, FxTextValue[T]): A =
    DslLayer.child(component) { mounted ?=>
      FxTextValue.applyTo(title)(mounted.setTextValue)
      body(using mounted)
    }
}

class Menu extends MenuItemComponent[jfxc.Menu] with MenuItemHost {
  override protected def createNative(): jfxc.Menu                     = new jfxc.Menu()
  override protected def nativeChildren: ObservableList[jfxc.MenuItem] = native.getItems
}

object Menu {
  def menu[T](title: T)(body: Menu ?=> Unit = ())(using AbstractComponent, FxTextValue[T]): Menu =
    MenuFactories.labeled(new Menu, title)(body)
}

/** A key combination that only carries the text of the menu's shortcut column: it never matches a
  * key event, so the scene accelerators registered for menu items never fire on it.
  */
final class ShortcutHint private (text: String) extends javafx.scene.input.KeyCombination() {
  override def `match`(event: javafx.scene.input.KeyEvent): Boolean = false
  override def getName: String                                     = text
  override def getDisplayText: String                              = text
  override def equals(other: Any): Boolean                         = this eq other.asInstanceOf[AnyRef]
  override def hashCode: Int                                       = System.identityHashCode(this)
}

object ShortcutHint {
  /** The hint for `text`, or null (no shortcut column) for empty text. */
  def of(text: String | Null): ShortcutHint | Null =
    if (text == null || text.isEmpty) null else new ShortcutHint(text)
}

class MenuItem extends MenuItemComponent[jfxc.MenuItem] {
  override protected def createNative(): jfxc.MenuItem = new jfxc.MenuItem()
}

object MenuItem {
  def menuItem[T](title: T)(
      body: MenuItem ?=> Unit = ()
  )(using AbstractComponent, FxTextValue[T]): MenuItem =
    MenuFactories.labeled(new MenuItem, title)(body)

  def menuItem(action: Action)(using AbstractComponent): MenuItem =
    menuItem(action)(_ ?=> ())

  def menuItem(action: Action)(
      body: MenuItem ?=> Unit
  )(using AbstractComponent): MenuItem =
    DslLayer.child(new MenuItem) { item ?=>
      bindActionState(item, action)
      onMenuAction(_ => action.trigger())(using item)
      body(using item)
    }

  /** Text, disabled state, accelerator and graphic of `action` on a menu entry (not its trigger). */
  private[menu] def bindActionState(item: MenuItemComponent[?], action: Action): Unit = {
    val native = item.menuItemNode
    action.bindTextTo(item)(str => item.setTextValue(str))
    action.bindDisabledTo(item)(disabled => native.setDisable(disabled))
    action.bindAcceleratorTo(item) { chordOpt =>
      native.setAccelerator(chordOpt.flatMap(_.toKeyCombination).orNull)
    }
    action.graphic().foreach { iconNode =>
      native.setGraphic(iconNode)
      item.ownFx(() => if (native.getGraphic eq iconNode) native.setGraphic(null))
    }
  }

  def accelerator[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< MenuItemComponent[?]): Option[javafx.scene.input.KeyCombination] =
    Option(ev(scope).menuItemNode.getAccelerator)

  def accelerator_=[C <: AbstractComponent](chord: Option[KeyChord])(using
      scope: C
  )(using ev: C <:< MenuItemComponent[?]): Unit =
    ev(scope).menuItemNode.setAccelerator(chord.flatMap(_.toKeyCombination).orNull)

  def accelerator_=[C <: AbstractComponent](chord: KeyChord)(using
      scope: C
  )(using ev: C <:< MenuItemComponent[?]): Unit =
    ev(scope).menuItemNode.setAccelerator(chord.toKeyCombination.orNull)

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def accelerator_=[C <: AbstractComponent](chordObs: ReadOnlyProperty[Option[KeyChord]])(using
      scope: C
  )(using ev: C <:< MenuItemComponent[?]): Unit =
    accelerator_=[C](chordObs.asObservable(using FxBridgeScope.componentScope(using scope)))

  def accelerator_=[C <: AbstractComponent](chordObs: ObservableValue[Option[KeyChord]])(using
      scope: C
  )(using ev: C <:< MenuItemComponent[?]): Unit = {
    val item = ev(scope).menuItemNode
    scope.ownFx(
      chordObs.subscribe { opt =>
        if (!scope.isDisposed) {
          item.setAccelerator(Option(opt).flatten.flatMap(_.toKeyCombination).orNull)
        }
      }
    )
  }

  def shortcutHint[C <: AbstractComponent](using scope: C)(using ev: C <:< MenuItemComponent[?]): String =
    Option(ev(scope).menuItemNode.getAccelerator).collect { case hint: ShortcutHint => hint.getDisplayText }.getOrElse("")

  /** Shows `text` right-aligned in the shortcut column of the item without binding a key, for keys
    * an application keymap handles itself. Empty text clears the column.
    */
  def shortcutHint_=[C <: AbstractComponent](text: String)(using
      scope: C
  )(using ev: C <:< MenuItemComponent[?]): Unit =
    ev(scope).menuItemNode.setAccelerator(ShortcutHint.of(text))

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def shortcutHint_=[C <: AbstractComponent](text: ReadOnlyProperty[String])(using
      scope: C
  )(using ev: C <:< MenuItemComponent[?]): Unit =
    shortcutHint_=[C](text.asObservable(using FxBridgeScope.componentScope(using scope)))

  def shortcutHint_=[C <: AbstractComponent](text: ObservableValue[String])(using
      scope: C
  )(using ev: C <:< MenuItemComponent[?]): Unit = {
    val item = ev(scope).menuItemNode
    scope.ownFx(
      text.subscribe { value =>
        if (!scope.isDisposed) item.setAccelerator(ShortcutHint.of(value))
      }
    )
  }

  def onMenuAction[C <: AbstractComponent](handler: ActionEvent => Unit)(using
      scope: C
  )(using
      ev: C <:< MenuItemComponent[?]
  ): Subscription = {
    val item                                 = ev(scope).menuItemNode
    val fxHandler: EventHandler[ActionEvent] = event => scope.environment.dispatch(handler(event))
    item.addEventHandler(ActionEvent.ACTION, fxHandler)
    scope.ownFx(() => item.removeEventHandler(ActionEvent.ACTION, fxHandler))
  }
}

class CheckMenuItem extends MenuItemComponent[jfxc.CheckMenuItem] with HasSelected {
  override protected def createNative(): jfxc.CheckMenuItem        = new jfxc.CheckMenuItem()
  override private[ui] def fxSelectedProperty: BooleanProperty    = native.selectedProperty()
  override private[ui] def getSelectedValue: Boolean              = native.isSelected
  override private[ui] def setSelectedValue(value: Boolean): Unit = native.setSelected(value)
}

object CheckMenuItem {
  def checkMenuItem[T](title: T)(body: CheckMenuItem ?=> Unit = ())(using
      AbstractComponent,
      FxTextValue[T]
  ): CheckMenuItem = MenuFactories.labeled(new CheckMenuItem, title)(body)

  /** A menu entry running `action` whose check mark shows `checked`, a state the application owns
    * (a display mode, a setting). A click only runs the action; the mark then follows `checked`
    * alone, so it never disagrees with the state, even when the action changes nothing.
    */
  def checkMenuItem(action: Action, checked: ObservableValue[Boolean])(
      body: CheckMenuItem ?=> Unit
  )(using AbstractComponent): CheckMenuItem =
    DslLayer.child(new CheckMenuItem) { item ?=>
      MenuItem.bindActionState(item, action)
      def show(): Unit = if (!item.isDisposed) item.setSelectedValue(java.lang.Boolean.TRUE.equals(checked.getValue))
      item.ownFx(checked.subscribe((_: Boolean) => show()))
      MenuItem.onMenuAction { _ =>
        action.trigger()
        show()
      }(using item)
      body(using item)
    }

  def checkMenuItem(action: Action, checked: ObservableValue[Boolean])(using AbstractComponent): CheckMenuItem =
    checkMenuItem(action, checked)(_ ?=> ())
}

class RadioMenuItem
    extends MenuItemComponent[jfxc.RadioMenuItem]
    with HasSelected
    with HasToggleGroup {
  override protected def createNative(): jfxc.RadioMenuItem        = new jfxc.RadioMenuItem()
  override private[ui] def fxSelectedProperty: BooleanProperty    = native.selectedProperty()
  override private[ui] def getSelectedValue: Boolean              = native.isSelected
  override private[ui] def setSelectedValue(value: Boolean): Unit = native.setSelected(value)
  override private[ui] def toggleGroupProperty: Property[jfxc.ToggleGroup] =
    native.toggleGroupProperty()
}

object RadioMenuItem {
  def radioMenuItem[T](title: T)(body: RadioMenuItem ?=> Unit = ())(using
      AbstractComponent,
      FxTextValue[T]
  ): RadioMenuItem = MenuFactories.labeled(new RadioMenuItem, title)(body)
}

class CustomMenuItem(hideOnClick: Boolean)
    extends MenuItemComponent[jfxc.CustomMenuItem]
    with HasContentSlot {
  override protected def createNative(): jfxc.CustomMenuItem =
    new jfxc.CustomMenuItem(null, hideOnClick)
  override private[ui] def contentProperty: Property[Node] = native.contentProperty()
}

object CustomMenuItem {
  def customMenuItem(hideOnClick: Boolean = true)(body: CustomMenuItem ?=> Unit = ())(using
      AbstractComponent
  ): CustomMenuItem = DslLayer.child(new CustomMenuItem(hideOnClick))(body)
}

class SeparatorMenuItem extends MenuItemComponent[jfxc.SeparatorMenuItem] {
  override protected def createNative(): jfxc.SeparatorMenuItem = new jfxc.SeparatorMenuItem()
}

object SeparatorMenuItem {
  def separatorMenuItem(body: SeparatorMenuItem ?=> Unit = ())(using
      AbstractComponent
  ): SeparatorMenuItem =
    DslLayer.child(new SeparatorMenuItem)(body)
}

class MenuButton extends LabeledComponent[jfxc.MenuButton] with MenuItemHost {
  override protected def createNode(): jfxc.MenuButton                 = new jfxc.MenuButton()
  override protected def nativeChildren: ObservableList[jfxc.MenuItem] = {
    val button = node
    FxThreadGuard.checkNodeMutation(button, "MenuButton.items")
    button.getItems
  }
}

object MenuButton {
  def menuButton[T](title: T)(body: MenuButton ?=> Unit = ())(using
      AbstractComponent,
      FxTextValue[T]
  ): MenuButton = MenuFactories.labeled(new MenuButton, title)(body)
}

class SplitMenuButton extends MenuButton {
  override protected def createNode(): jfxc.SplitMenuButton = new jfxc.SplitMenuButton()
}

object SplitMenuButton {
  def splitMenuButton[T](title: T)(body: SplitMenuButton ?=> Unit = ())(using
      AbstractComponent,
      FxTextValue[T]
  ): SplitMenuButton = MenuFactories.labeled(new SplitMenuButton, title)(body)
}

class ContextMenu extends NativeComponent[jfxc.ContextMenu] with MenuItemHost {
  override protected def createNative(): jfxc.ContextMenu              = new jfxc.ContextMenu()
  override protected def nativeChildren: ObservableList[jfxc.MenuItem] = native.getItems
}

object ContextMenu {
  def contextMenu[C <: AbstractComponent](body: ContextMenu ?=> Unit)(using
      scope: C
  )(using
      ev: C <:< HasContextMenu
  ): ContextMenu = {
    val prop = ev(scope).contextMenuProperty
    require(prop.getValue == null, s"${scope.getClass.getSimpleName} already has a context menu.")
    DslLayer.detached(new ContextMenu, scope) { menu ?=>
      val popup = menu.native
      menu.ownFx { () =>
        if (prop.getValue eq popup) prop.setValue(null)
        popup.hide()
        popup.getItems.clear()
      }
      body(using menu)
      prop.setValue(popup)
    }
  }
}
