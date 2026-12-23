package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.{PageHistory, Rendering}
import com.anjunar.scalaee.ui.component.AbstractComponent
import org.scalajs.dom

import scala.scalajs.js

/** The browser's session history as far as the router drives it: the entries it writes, the
  * Back/Forward signal it answers, and the scroll position that goes with a new entry.
  *
  * Separated from the router so its history behaviour can be exercised without a browser.
  */
private[router] trait RouterHistory {

  def pushState(url: String): Unit

  def replaceState(url: String): Unit

  /** Goes back to the entry that the one shown was made from, if that is the page at `url`; false if it is not. The
    * browser announces it as a way of the user's.
    */
  def back(url: String): Boolean

  /** Registers for Back/Forward; the browser has already moved to the entry when it fires. */
  def onPopState(listener: () => Unit): Subscription

  /** Runs `body` once the browser has painted the page that the pending scroll belongs to. */
  def afterPaint(body: () => Unit): Unit

  /** Scrolls to the fragment, or to the top without one. False when the fragment's element is not
    * in the document yet.
    */
  def scrollTo(fragment: Option[String]): Boolean
}

private[router] object RouterHistory {

  /** The history of the browser that shows `component`: this window's, or that of a page that runs on a server (16.5). */
  def of(component: AbstractComponent): RouterHistory = {
    val elsewhere = Rendering.history(using component)
    if (elsewhere == null) Browser else new Elsewhere(elsewhere.nn)
  }

  private final class Elsewhere(page: PageHistory) extends RouterHistory {
    override def pushState(url: String): Unit                        = page.pushState(url)
    override def replaceState(url: String): Unit                     = page.replaceState(url)
    override def back(url: String): Boolean                          = { page.back(url); true }
    override def onPopState(listener: () => Unit): Subscription      = page.onPopState(listener)
    override def afterPaint(body: () => Unit): Unit                  = page.afterPaint(body)
    override def scrollTo(fragment: Option[String]): Boolean         = page.scrollTo(fragment)
  }

  /** `window.history`, `popstate`, and the window's scroll position. */
  object Browser extends RouterHistory {

    // What an entry was made from is with the entry, so that a document that is loaded again knows it as well.
    private def state(from: String | Null): js.Any | Null = if (from == null) null else js.Dynamic.literal(from = from)

    private def from: String | Null = {
      val state = dom.window.history.state.asInstanceOf[js.Dynamic]
      if (state == null || js.typeOf(state) != "object" || js.typeOf(state.from) != "string") null else state.from.asInstanceOf[String]
    }

    private var isLeaving = false

    override def pushState(url: String): Unit = {
      val location = dom.window.location
      dom.window.history.pushState(state(location.pathname + location.search + location.hash), "", url)
    }

    override def replaceState(url: String): Unit =
      dom.window.history.replaceState(state(from), "", url)

    override def back(url: String): Boolean = {
      val before = from
      val isPage = before != null && PageHistory.isPage(before.nn, url)
      // The browser goes in a moment, and a second click until then is not a second way.
      if (isPage && !isLeaving) {
        isLeaving = true
        val gone: js.Function1[dom.Event, Unit] = _ => isLeaving = false
        dom.window.addEventListener("popstate", gone, js.Dynamic.literal(once = true, capture = true).asInstanceOf[dom.EventListenerOptions])
        dom.window.history.back()
      }
      isPage
    }

    override def onPopState(listener: () => Unit): Subscription = {
      val handler: js.Function1[dom.Event, Unit] = _ => listener()

      dom.window.addEventListener("popstate", handler)
      Subscription.onClose(dom.window.removeEventListener("popstate", handler))
    }

    override def afterPaint(body: () => Unit): Unit =
      dom.window.requestAnimationFrame(_ => body())

    override def scrollTo(fragment: Option[String]): Boolean =
      fragment match {
        case Some(id) =>
          Option(dom.document.getElementById(id)).exists { target =>
            target.scrollIntoView()
            true
          }

        case None =>
          dom.window.scrollTo(0, 0)
          true
      }
  }
}
