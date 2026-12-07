package com.anjunar.scalaee.ui.javafx.control.button

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.control.{Action, HasSelected, HasToggleGroup, LabeledComponent}
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.javafx.dsl.EventDsl
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxThreadGuard}
import javafx.beans.property as jfxp
import javafx.scene.{control as jfxc}

class Button extends LabeledComponent[jfxc.Button] {
  override protected def createNode(): jfxc.Button = new jfxc.Button()
}

object Button {
  def button[T](label: T)(body: Button ?=> Unit = ())(using
      parent: AbstractComponent,
      tv: FxTextValue[T]
  ): Button =
    DslLayer.child(new Button()) { btn ?=>
      FxTextValue.applyTo(label) { str =>
        if (!btn.isDisposed) btn.setTextValue(str)
      }(using tv, btn)
      body(using btn)
    }

  def button(body: Button ?=> Unit)(using parent: AbstractComponent): Button =
    DslLayer.child(new Button())(body)

  def button(action: Action)(using parent: AbstractComponent): Button =
    button(action)(_ ?=> ())

  def button(action: Action)(body: Button ?=> Unit)(using
      parent: AbstractComponent
  ): Button =
    DslLayer.child(new Button()) { btn ?=>
      val n = btn.node
      action.bindTextTo(btn)(str => btn.setTextValue(str))
      action.bindDisabledTo(btn)(disabled => n.setDisable(disabled))
      action.graphic().foreach { iconNode =>
        n.setGraphic(iconNode)
        btn.ownFx(() => if (n.getGraphic eq iconNode) n.setGraphic(null))
      }
      EventDsl.onAction(_ => action.trigger())(using btn)
      body(using btn)
    }

  def defaultButton[C <: AbstractComponent](using scope: C)(using ev: C <:< Button): Boolean =
    ev(scope).node.isDefaultButton

  def defaultButton_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< Button): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Button.defaultButton")
    n.setDefaultButton(value)
  }

  def cancelButton[C <: AbstractComponent](using scope: C)(using ev: C <:< Button): Boolean =
    ev(scope).node.isCancelButton

  def cancelButton_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< Button): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Button.cancelButton")
    n.setCancelButton(value)
  }
}

class ToggleButton extends LabeledComponent[jfxc.ToggleButton] with HasSelected with HasToggleGroup {
  override protected def createNode(): jfxc.ToggleButton = new jfxc.ToggleButton()

  override private[ui] def getSelectedValue: Boolean = node.isSelected
  override private[ui] def setSelectedValue(value: Boolean): Unit = {
    FxThreadGuard.checkNodeMutation(node, "ToggleButton.selected")
    node.setSelected(value)
  }
  override private[ui] def fxSelectedProperty: jfxp.BooleanProperty = node.selectedProperty()
  override private[ui] def toggleGroupProperty: jfxp.Property[jfxc.ToggleGroup] = node.toggleGroupProperty()
}

object ToggleButton {
  def toggleButton[T](label: T)(body: ToggleButton ?=> Unit = ())(using
      parent: AbstractComponent,
      tv: FxTextValue[T]
  ): ToggleButton =
    DslLayer.child(new ToggleButton()) { tb ?=>
      FxTextValue.applyTo(label) { str =>
        if (!tb.isDisposed) tb.setTextValue(str)
      }(using tv, tb)
      body(using tb)
    }

  export com.anjunar.scalaee.ui.javafx.control.ControlDsl.{toggleGroup, toggleGroup_=}
}

class RadioButton extends ToggleButton {
  override protected def createNode(): jfxc.RadioButton = new jfxc.RadioButton()
}

object RadioButton {
  def radioButton[T](label: T)(body: RadioButton ?=> Unit = ())(using
      parent: AbstractComponent,
      tv: FxTextValue[T]
  ): RadioButton =
    DslLayer.child(new RadioButton()) { rb ?=>
      FxTextValue.applyTo(label) { str =>
        if (!rb.isDisposed) rb.setTextValue(str)
      }(using tv, rb)
      body(using rb)
    }
}

class CheckBox extends LabeledComponent[jfxc.CheckBox] with HasSelected {
  override protected def createNode(): jfxc.CheckBox = new jfxc.CheckBox()

  override private[ui] def getSelectedValue: Boolean = node.isSelected
  override private[ui] def setSelectedValue(value: Boolean): Unit = {
    FxThreadGuard.checkNodeMutation(node, "CheckBox.selected")
    node.setSelected(value)
  }
  override private[ui] def fxSelectedProperty: jfxp.BooleanProperty = node.selectedProperty()
}

object CheckBox {
  def checkBox[T](label: T)(body: CheckBox ?=> Unit = ())(using
      parent: AbstractComponent,
      tv: FxTextValue[T]
  ): CheckBox =
    DslLayer.child(new CheckBox()) { cb ?=>
      FxTextValue.applyTo(label) { str =>
        if (!cb.isDisposed) cb.setTextValue(str)
      }(using tv, cb)
      body(using cb)
    }

  def checkBox[T](label: T, bound: jfxp.BooleanProperty)(body: CheckBox ?=> Unit)(using
      parent: AbstractComponent,
      tv: FxTextValue[T]
  ): CheckBox =
    checkBox(label) { cb ?=>
      com.anjunar.scalaee.ui.javafx.control.ControlDsl.bindSelected(bound)(using cb)
      body(using cb)
    }

  /** The same for a holder, through Property's bridge in the box's scope (13.2). */
  def checkBox[T](label: T, bound: com.anjunar.scalaee.property.Property[Boolean])(body: CheckBox ?=> Unit)(using
      parent: AbstractComponent,
      tv: FxTextValue[T]
  ): CheckBox =
    checkBox(label) { cb ?=>
      com.anjunar.scalaee.ui.javafx.control.ControlDsl.bindSelected(bound)(using cb)
      body(using cb)
    }

  def allowIndeterminate[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< CheckBox): Boolean =
    ev(scope).node.isAllowIndeterminate

  def allowIndeterminate_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< CheckBox): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "CheckBox.allowIndeterminate")
    n.setAllowIndeterminate(value)
  }

  def indeterminate[C <: AbstractComponent](using scope: C)(using ev: C <:< CheckBox): Boolean =
    ev(scope).node.isIndeterminate

  def indeterminate_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< CheckBox): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "CheckBox.indeterminate")
    n.setIndeterminate(value)
  }

  def indeterminate_=[C <: AbstractComponent, S](value: S)(using
      scope: C
  )(using ev: C <:< CheckBox, src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "CheckBox.indeterminate")
        comp.node.setIndeterminate(v)
      }
    })
  }
}

class Hyperlink extends LabeledComponent[jfxc.Hyperlink] {
  override protected def createNode(): jfxc.Hyperlink = new jfxc.Hyperlink()
}

object Hyperlink {
  def hyperlink[T](label: T)(body: Hyperlink ?=> Unit = ())(using
      parent: AbstractComponent,
      tv: FxTextValue[T]
  ): Hyperlink =
    DslLayer.child(new Hyperlink()) { hl ?=>
      FxTextValue.applyTo(label) { str =>
        if (!hl.isDisposed) hl.setTextValue(str)
      }(using tv, hl)
      body(using hl)
    }

  /** Opens `uri` via `FxRuntime.hostServices` (`HostServices.showDocument`, §3.6). */
  def openDocument(uri: String): Boolean = {
    FxRuntime.hostServices match {
      case Some(hs) =>
        hs.showDocument(uri)
        true
      case None =>
        false
    }
  }
}
