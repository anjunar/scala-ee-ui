package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

/** The `<head>` element, filled by the [[DocumentHead]] of the surrounding tree.
  *
  * It composes no children of its own. What belongs in a head is decided by pages and components that compose long
  * after it, so the element only provides the place to write to: once it is mounted it hands its host to the
  * [[DocumentHead]], which writes into it from then on.
  *
  * Consequently it needs one. Rendering a head that quietly stays empty because nobody provided a [[DocumentHead]] is
  * the failure mode ARCHITECTURE.md §7 rules out, so this reports it.
  */
class Head extends ElementComponent {
  val tagName = "head"

  override def afterCompose(): Unit = {
    val documentHead = DocumentHead.requireCurrent(using this)
    // The `<html>` element is the host this one is mounted into; its node decides the backend (D3).
    val html = _mountHost match {
      case element: ElementComponent => Some(element.host)
      case _                         => None
    }
    documentHead.connect(host.headSink(html))
  }
}

object Head {
  def head(body: Head ?=> Unit = {})(using AbstractComponent): Head =
    DslLayer.child(new Head()) {
      body
    }
}
