package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.ui.browser.{RenderTree, TextNode}
import com.anjunar.scalaee.ui.component.{AbstractComponent, ChildHost, HostNode, PhysicalComponent, UiThread}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.text.{ResolvedText, TextValue}

/** A text node. Its node is created with its text, or claimed from the server and then given its text. */
class TextComponent(initial: String = "") extends PhysicalComponent {

  private var textNode: TextNode | Null = null
  private var pendingText: String       = initial

  // The setters call the guard of T3 first (10.1).
  def setText(value: String): Unit = {
    UiThread.check("text")(using this)
    if (textNode != null) textNode.setText(value)
    pendingText = value
  }

  def spliceText(start: Int, deleteCount: Int, inserted: String): Unit = {
    UiThread.check("text")(using this)
    if (textNode != null) {
      textNode.spliceText(start, deleteCount, inserted)
      pendingText = textNode.getText
    } else {
      require(
        start >= 0 && start <= pendingText.length && deleteCount >= 0 &&
          deleteCount <= pendingText.length - start,
        "Text splice is outside the UTF-16 range."
      )
      pendingText = pendingText.take(start) + inserted + pendingText.drop(start + deleteCount)
    }
  }

  def getText: String =
    if (textNode != null) textNode.getText else pendingText

  /** Only for a detached mount; otherwise the host creates the node (D1). */
  override protected def create(): HostNode = RenderTree.nodeParent(this).newText(pendingText)

  override private[ui] def onHostAttached(host: ChildHost): Unit =
    if (textNode == null) {
      val node = _host.asInstanceOf[TextNode]
      textNode = node
      node.setText(pendingText)
    }
}

final class BoundTextComponent(text: ReadOnlyProperty[String]) extends TextComponent(text.get) {
  override def compose(): Unit =
    own(text.observe(setText))
}

object TextComponent {
  def bind(text: ReadOnlyProperty[String]): TextComponent =
    new BoundTextComponent(text)

  /** A plain value is a text written once and registers nothing (18.2); a holder or a message is followed. */
  def bind[T](text: T)(using textValue: TextValue[T], owner: AbstractComponent): TextComponent =
    textValue.resolve(text) match {
      case ResolvedText.Static(value)    => new TextComponent(value)
      case ResolvedText.Reactive(source) => new BoundTextComponent(source)
    }

  def text[T](
      label: T
  )(body: TextComponent ?=> Unit = {})(using
      AbstractComponent,
      TextValue[T]
  ): TextComponent =
    DslLayer.child(bind(label)) {
      body
    }
}
