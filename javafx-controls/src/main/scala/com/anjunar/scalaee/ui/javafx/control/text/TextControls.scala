package com.anjunar.scalaee.ui.javafx.control.text

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.control.{ControlComponent, HasEditable, HasEditableText, HasPromptText, LabeledComponent}
import com.anjunar.scalaee.ui.javafx.dsl.HasAlignment
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxIntSource, FxThreadGuard}
import javafx.beans.property as jfxp
import javafx.geometry.Pos
import javafx.scene.{Node, control as jfxc}

class Label extends LabeledComponent[jfxc.Label] {
  override protected def createNode(): jfxc.Label = new jfxc.Label()
}

object Label {
  def label[T](content: T)(body: Label ?=> Unit = ())(using
      parent: AbstractComponent,
      tv: FxTextValue[T]
  ): Label =
    DslLayer.child(new Label()) { lbl ?=>
      FxTextValue.applyTo(content) { str =>
        if (!lbl.isDisposed) lbl.setTextValue(str)
      }(using tv, lbl)
      body(using lbl)
    }

  def wrapText[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< LabeledComponent[?]): Boolean =
    ev(scope).labeledNode.isWrapText

  def wrapText_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< LabeledComponent[?]): Unit = {
    val n = ev(scope).labeledNode
    FxThreadGuard.checkNodeMutation(n, "Labeled.wrapText")
    n.setWrapText(value)
  }

  def wrapText_=[C <: AbstractComponent, S](value: S)(using
      scope: C
  )(using ev: C <:< LabeledComponent[?], src: FxBooleanSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.labeledNode, "Labeled.wrapText")
        comp.labeledNode.setWrapText(v)
      }
    })
  }

  def labelFor[C <: AbstractComponent](target: Node)(using
      scope: C
  )(using ev: C <:< Label): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "Label.labelFor")
    n.setLabelFor(target)
  }
}

abstract class TextInputComponent[N <: jfxc.TextInputControl]
    extends ControlComponent[N]
    with HasEditableText
    with HasPromptText
    with HasEditable {

  final def textInputNode: jfxc.TextInputControl = node

  override private[ui] def getTextValue: String = Option(textInputNode.getText).getOrElse("")
  override private[ui] def setTextValue(value: String): Unit = {
    FxThreadGuard.checkNodeMutation(textInputNode, "TextInput.text")
    textInputNode.setText(if (value == null) "" else value)
  }
  override private[ui] def fxTextProperty: jfxp.StringProperty = textInputNode.textProperty()

  override private[ui] def getPromptTextValue: String =
    Option(textInputNode.getPromptText).getOrElse("")
  override private[ui] def setPromptTextValue(value: String): Unit = {
    FxThreadGuard.checkNodeMutation(textInputNode, "TextInput.promptText")
    textInputNode.setPromptText(if (value == null) "" else value)
  }

  override private[ui] def getEditableValue: Boolean = textInputNode.isEditable
  override private[ui] def setEditableValue(value: Boolean): Unit = {
    FxThreadGuard.checkNodeMutation(textInputNode, "TextInput.editable")
    textInputNode.setEditable(value)
  }
}

class TextField extends TextInputComponent[jfxc.TextField] with HasAlignment {
  override protected def createNode(): jfxc.TextField = new jfxc.TextField()

  override private[ui] def getAlignmentValue: Pos = node.getAlignment
  override private[ui] def setAlignmentValue(value: Pos): Unit = {
    FxThreadGuard.checkNodeMutation(node, "TextField.alignment")
    node.setAlignment(value)
  }
}

object TextField {
  def textField(body: TextField ?=> Unit = ())(using AbstractComponent): TextField =
    DslLayer.child(new TextField())(body)

  def textField(bound: jfxp.Property[String])(body: TextField ?=> Unit)(using
      AbstractComponent
  ): TextField =
    DslLayer.child(new TextField()) { tf ?=>
      com.anjunar.scalaee.ui.javafx.control.ControlDsl.bindText(bound)(using tf)
      body(using tf)
    }

  /** The same for a holder, through Property's bridge in the field's scope (13.2). */
  def textField(bound: com.anjunar.scalaee.property.Property[String])(body: TextField ?=> Unit)(using
      AbstractComponent
  ): TextField =
    DslLayer.child(new TextField()) { tf ?=>
      com.anjunar.scalaee.ui.javafx.control.ControlDsl.bindText(bound)(using tf)
      body(using tf)
    }

  def prefColumnCount[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< TextField): Int =
    ev(scope).node.getPrefColumnCount

  def prefColumnCount_=[C <: AbstractComponent](value: Int)(using
      scope: C
  )(using ev: C <:< TextField): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TextField.prefColumnCount")
    n.setPrefColumnCount(value)
  }

  def prefColumnCount_=[C <: AbstractComponent, S](value: S)(using
      scope: C
  )(using ev: C <:< TextField, src: FxIntSource[S]): Unit = {
    val comp = ev(scope)
    comp.ownFx(src.observe(value) { v =>
      if (!comp.isDisposed) {
        FxThreadGuard.checkNodeMutation(comp.node, "TextField.prefColumnCount")
        comp.node.setPrefColumnCount(v)
      }
    })
  }

  /** While the field has no focus, keeps its caret at the end of the text, so that a text wider
    * than the field shows its end: a long path its last folder rather than its drive.
    */
  def keepEndVisible[C <: AbstractComponent](using scope: C)(using ev: C <:< TextField): Unit = {
    val comp = ev(scope)
    val n    = comp.node
    def toEnd(): Unit =
      if (!comp.isDisposed && !n.isFocused && n.getCaretPosition != n.getLength) {
        FxThreadGuard.checkNodeMutation(n, "TextField.caret")
        n.end()
      }
    // Setting the text moves the caret to the start after the text listeners ran: follow the caret.
    comp.ownFx(n.caretPositionProperty().subscribe((_: Number) => toEnd()))
    comp.ownFx(n.textProperty().subscribe((_: String) => toEnd()))
    comp.ownFx(n.focusedProperty().subscribe((focused: java.lang.Boolean) => if (!focused) toEnd()))
  }

  def textFormatter[V, C <: AbstractComponent](formatter: jfxc.TextFormatter[V] | Null)(using
      scope: C
  )(using ev: C <:< TextInputComponent[?]): Unit = {
    val n = ev(scope).textInputNode
    FxThreadGuard.checkNodeMutation(n, "TextInput.textFormatter")
    n.setTextFormatter(formatter)
  }
}

class PasswordField extends TextField {
  override protected def createNode(): jfxc.PasswordField = new jfxc.PasswordField()
}

object PasswordField {
  def passwordField(body: PasswordField ?=> Unit = ())(using AbstractComponent): PasswordField =
    DslLayer.child(new PasswordField())(body)

  def passwordField(bound: jfxp.Property[String])(body: PasswordField ?=> Unit)(using
      AbstractComponent
  ): PasswordField =
    DslLayer.child(new PasswordField()) { pf ?=>
      com.anjunar.scalaee.ui.javafx.control.ControlDsl.bindText(bound)(using pf)
      body(using pf)
    }

  /** The same for a holder (13.2). */
  def passwordField(bound: com.anjunar.scalaee.property.Property[String])(body: PasswordField ?=> Unit)(using
      AbstractComponent
  ): PasswordField =
    DslLayer.child(new PasswordField()) { pf ?=>
      com.anjunar.scalaee.ui.javafx.control.ControlDsl.bindText(bound)(using pf)
      body(using pf)
    }
}

class TextArea extends TextInputComponent[jfxc.TextArea] {
  override protected def createNode(): jfxc.TextArea = new jfxc.TextArea()
}

object TextArea {
  def textArea(body: TextArea ?=> Unit = ())(using AbstractComponent): TextArea =
    DslLayer.child(new TextArea())(body)

  def textArea(bound: jfxp.Property[String])(body: TextArea ?=> Unit)(using
      AbstractComponent
  ): TextArea =
    DslLayer.child(new TextArea()) { ta ?=>
      com.anjunar.scalaee.ui.javafx.control.ControlDsl.bindText(bound)(using ta)
      body(using ta)
    }

  /** The same for a holder (13.2). */
  def textArea(bound: com.anjunar.scalaee.property.Property[String])(body: TextArea ?=> Unit)(using
      AbstractComponent
  ): TextArea =
    DslLayer.child(new TextArea()) { ta ?=>
      com.anjunar.scalaee.ui.javafx.control.ControlDsl.bindText(bound)(using ta)
      body(using ta)
    }

  def wrapAreaText[C <: AbstractComponent](using scope: C)(using ev: C <:< TextArea): Boolean =
    ev(scope).node.isWrapText

  def wrapAreaText_=[C <: AbstractComponent](value: Boolean)(using
      scope: C
  )(using ev: C <:< TextArea): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TextArea.wrapText")
    n.setWrapText(value)
  }

  def prefRowCount[C <: AbstractComponent](using scope: C)(using ev: C <:< TextArea): Int =
    ev(scope).node.getPrefRowCount

  def prefRowCount_=[C <: AbstractComponent](value: Int)(using
      scope: C
  )(using ev: C <:< TextArea): Unit = {
    val n = ev(scope).node
    FxThreadGuard.checkNodeMutation(n, "TextArea.prefRowCount")
    n.setPrefRowCount(value)
  }
}
