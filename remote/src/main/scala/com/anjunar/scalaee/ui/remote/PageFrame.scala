package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.{HostElement, PageHistory}
import com.anjunar.scalaee.ui.html.HeadEntry

/** What is around the element that shows a page, and the page has a say in: the browser's address, its scrolling and the
  * head of the document (ARCHITECTURE 16.5). Whoever shows the page decides what becomes of it: the window's own, if the
  * page has the window to itself, or what another application around it gives away.
  *
  * The way back, that the browser has gone to an address, is `LivePageView.moved`.
  */
trait PageFrame {

  /** The page has gone to an address of its own: a new entry in the history, or another address for the one shown. What
    * the page changes with it is not shown yet.
    */
  def navigate(address: String, replaces: Boolean): Unit

  /** The page wants to be left for the one at `address`: back to the entry that the one shown was made from, if it is
    * that page (`PageFrame.isPage`), else with this address for the entry shown. Either way the page does not know of it
    * yet, and hears it as a `moved`.
    */
  def back(address: String): Unit

  /** Scrolls to this element of the page, or for `null` to its top. */
  def scrollTo(element: HostElement | Null): Unit

  /** All that the page wants in the head of the document, in place of what it wanted before, and the attributes of the
    * `<html>` element.
    */
  def describe(entries: List[HeadEntry], attributes: List[(String, String)]): Unit

  /** The browser loads a file from this address, and the page stays. */
  def download(address: String): Unit

  /** The page has changed what it shows. `isThere` says that it knows where the browser has gone, or has to say nothing
    * about it: not while a `moved` is on its way.
    */
  def shown(isThere: Boolean): Unit
}

object PageFrame {

  /** Whether an entry at the address `from` is the page at `wanted`, for [[PageFrame.back]]. */
  def isPage(from: String, wanted: String): Boolean = PageHistory.isPage(from, wanted)

  /** For a page that has nothing around it. */
  val None: PageFrame = new PageFrame {
    def navigate(address: String, replaces: Boolean): Unit                              = ()
    def back(address: String): Unit                                                     = ()
    def scrollTo(element: HostElement | Null): Unit                                     = ()
    def describe(entries: List[HeadEntry], attributes: List[(String, String)]): Unit    = ()
    def download(address: String): Unit                                                 = ()
    def shown(isThere: Boolean): Unit                                                   = ()
  }
}
