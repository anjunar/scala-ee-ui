package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.ui.browser.{HostMutationGuard, HtmlText, TextNode}

final class SsrTextNode(private var value: String) extends TextNode, SsrNode {
  def setText(next: String): Unit =
    if (value != next) {
      HostMutationGuard.checkWrite(this)
      value = next
    }
  def getText: String = value

  // An empty text node serializes to nothing, and a browser then parses no node at all — but the
  // client builds one, and hydration goes looking for it. So an empty text leaves an anchor, the
  // same way a Condition leaves its start and end markers. Hydration's claimText turns the anchor
  // back into a text node.
  def renderHtml(): String =
    if (value.isEmpty) HtmlText.EmptyAnchor
    else HtmlText.escape(value)
}
