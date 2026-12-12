package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.ui.browser.CommentNode

final class SsrCommentNode(val text: String) extends CommentNode, SsrNode {
  def renderHtml(): String = s"<!--${escapeComment(text)}-->"

  /** No `--` in the text, three dashes in a row included, and no `>` or `->` at its start, which end a comment at once. */
  private def escapeComment(value: String): String = {
    val apart =
      if (value.indexOf("--") < 0) value
      else {
        val out = new StringBuilder
        for (c <- value) {
          if (c == '-' && out.nonEmpty && out.last == '-') out.append(' ')
          out.append(c)
        }
        out.toString
      }
    if (apart.startsWith(">") || apart.startsWith("->")) " " + apart else apart
  }
}
