package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.property.{Property, ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.browser.{DomNodes, Rendering, TextAreaContent}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import org.scalajs.dom

import scala.scalajs.js

/** Native textarea primitive. Form binding, source parsing and composition policy belong to users of this component.
  * Hydration adopts the live value without changing focus or selection.
  */
class TextArea(initial: String = "") extends ElementComponent {
  val tagName                                 = "textarea"
  private var content: TextAreaContent | Null = null
  private var pending                         = TextAreaContent.normalize(initial)
  private var baseline                        = pending
  private val observed                        = Property(pending)
  val valueProperty: ReadOnlyProperty[String] = observed

  def value: String        = if (content == null) pending else content.nn.value
  def defaultValue: String = if (content == null) baseline else content.nn.defaultValue

  def setValue(value: String): Unit = {
    require(!isDisposed, "Textarea is disposed.")
    val next = TextAreaContent.normalize(value)
    if (content != null) content.nn.setValue(next)
    pending = next
    observed.set(this.value)
  }

  def setDefaultValue(value: String): Unit = {
    require(!isDisposed, "Textarea is disposed.")
    val next = TextAreaContent.normalize(value)
    if (content != null) content.nn.setDefaultValue(next)
    else if (pending == baseline) pending = next
    baseline = next
    observed.set(this.value)
  }

  def reset(): Unit = {
    require(!isDisposed, "Textarea is disposed.")
    if (content != null) content.nn.reset() else pending = baseline
    observed.set(value)
  }

  /** Reads native changes, including script-set values which do not dispatch input. */
  def readNativeValue(): String = {
    val current = value
    observed.set(current)
    current
  }

  override def compose(): Unit = {
    // The textarea's RCDATA is owned by the value adapter, not by text components: while it hydrates, it takes the
    // server's content as it is and claims nothing below it.
    val hydrating = Rendering.isHydrating(using this)
    val attached  = host.attachTextAreaContent(baseline, hydrating)
    content = attached
    if (hydrating) _stream.nn.takeRest()
    if (!hydrating && pending != baseline) attached.setValue(pending)
    observed.set(value)
    own(onDisposable("input")(_ => readNativeValue()))
    DomNodes.option(host).foreach { raw =>
      val node = raw.asInstanceOf[dom.HTMLTextAreaElement]
      // A reset event fires on the form before its default action. Read after that action, and respect cancellation.
      // Use the owner document so later association with another form works.
      val listener: js.Function1[dom.Event, Unit] = event =>
        if (node.form != null && event.target == node.form) {
          js.Promise.resolve[Unit](()).`then`[Unit] { (_: Unit) =>
            if (!isDisposed && !event.defaultPrevented) readNativeValue()
            ()
          }
        }
      node.ownerDocument.addEventListener("reset", listener, true)
      own(Subscription.onClose(node.ownerDocument.removeEventListener("reset", listener, true)))
    }
  }
}

object TextArea {
  def textArea(initial: String = "")(body: TextArea ?=> Unit = {})(using
      AbstractComponent
  ): TextArea = DslLayer.child(new TextArea(initial))(body)
}
