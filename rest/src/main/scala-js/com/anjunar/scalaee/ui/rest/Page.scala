package com.anjunar.scalaee.ui.rest

import scala.scalajs.js

/** The page a program runs in, for [[PageAnswers.inPage]]. */
private[rest] object Page:

  /** The text of the element `id`, which leaves the document, and the page's origin. */
  def take(id: String): Option[(String, String)] =
    if js.typeOf(js.Dynamic.global.document) == "undefined" then None
    else
      val element = js.Dynamic.global.document.getElementById(id)
      if element == null then None
      else
        element.remove()
        Some((element.textContent.asInstanceOf[String], js.Dynamic.global.location.origin.asInstanceOf[String]))
