package com.anjunar.scalaee.ui.browser

/** The cookies of a browser that shows a tree from elsewhere, as far as a list keeps its place in one for the next visit
  * (ARCHITECTURE 16.5). A render root has them if it can ask that browser.
  */
private[ui] trait PageCookies {

  /** As `document.cookie` says them: those at least whose names begin with [[PageCookies.ListPrefix]]. */
  def all: String

  /** Sets one in the browser, `text` as for `document.cookie`. */
  def set(text: String): Unit
}

private[ui] object PageCookies {

  /** What the names of the lists' cookies begin with. */
  final val ListPrefix = "ui-crawl-"
}
