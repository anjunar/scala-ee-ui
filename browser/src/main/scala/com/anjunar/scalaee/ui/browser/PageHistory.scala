package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription

/** The history of a browser that shows a tree from elsewhere, as far as a router drives it (ARCHITECTURE 16.5): a render
  * root has one if its browser's window cannot be called from here, as a page's on a server.
  */
private[ui] trait PageHistory {

  /** A new entry, and the browser shows this address. */
  def pushState(url: String): Unit

  /** The entry shown gets this address. */
  def replaceState(url: String): Unit

  /** Leaves the entry shown for the one it was made from, if that is the page at `url`; else the entry gets this address.
    * The root hears of either as of a way of the user's.
    */
  def back(url: String): Unit

  /** The user has gone to another entry, whose address the root's `browserUrl` says by then. */
  def onPopState(listener: () => Unit): Subscription

  /** Runs `body` when the page that is made now can be scrolled in. */
  def afterPaint(body: () => Unit): Unit

  /** Scrolls to the element with this id, or to the top. False while the page has no such element. */
  def scrollTo(fragment: Option[String]): Boolean
}

private[ui] object PageHistory {

  /** Whether the entry at the address `from` is the page at `wanted`: a place on it is no other page, and a query is only
    * where `wanted` has one, so that the way back to a list is one to the list as it was searched.
    */
  def isPage(from: String, wanted: String): Boolean = {
    def cut(address: String, at: Char): String = {
      val end = address.indexOf(at.toInt)
      if (end < 0) address else address.substring(0, end)
    }
    val shown = cut(from, '#')
    val asked = cut(wanted, '#')
    shown == asked || (asked.indexOf('?'.toInt) < 0 && cut(shown, '?') == asked)
  }
}
