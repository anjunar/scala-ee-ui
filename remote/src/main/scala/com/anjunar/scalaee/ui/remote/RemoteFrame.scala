package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.{HostChecks, PageHistory}
import com.anjunar.scalaee.ui.html.{HeadEntry, HeadSink}
import com.anjunar.scalaee.ui.component.UiErrorHandler

import scala.collection.mutable
import scala.util.control.NonFatal

/** The page's end of its [[PageFrame]] (ARCHITECTURE 16.5): the history that its router drives, and the head that its
  * `DocumentHead` writes. As with the mirror, what goes out is what holds at the end of the turn.
  *
  * The browser's history is the user's as well, and the user is there first: every [[Protocol.Navigate]] says how many of
  * the user's own ways the page knew, and the browser passes it over if there have been more since. The page hears of
  * them in the order they were gone, and is then where the browser is.
  */
private[remote] final class RemoteFrame(container: RemoteElement, errors: UiErrorHandler, start: String) extends PageHistory, HeadSink {
  import RemoteFrame.*

  Protocol.requireAddress(start)

  private var current   = start
  private var ways      = 0 // that the user has gone, as far as the page knows
  private var listeners = Vector.empty[() => Unit]

  private var steps                              = Vector.empty[Step]
  private var afterwards: (() => Unit) | Null    = null
  private var leavesFor: String | Null           = null
  private var place: RemoteElement | Null        = null
  private var isPlaceWanted                      = false
  private var head: String                       = "[]" // as the browser has it
  private var nextHead: String | Null            = null
  private val downloads                          = mutable.ArrayBuffer.empty[String]

  /** Where the browser is, as far as the page knows. */
  def address: String = current

  // --- the history ------------------------------------------------------------------------------------------------------

  def pushState(url: String): Unit = go(url, replaces = false)

  def replaceState(url: String): Unit = go(url, replaces = true)

  /** An entry of this turn that is replaced in this turn was never there. */
  private def go(url: String, replaces: Boolean): Unit = {
    val address = valid(url)
    current = address
    leavesFor = null
    if (replaces && steps.nonEmpty) steps = steps.init :+ new Step(address, steps.last.replaces)
    else steps :+= new Step(address, replaces)
  }

  private def valid(url: String): String = {
    val address = Protocol.written(url)
    Protocol.requireAddress(address)
    address
  }

  /** What the entry shown was made from is with the browser. */
  def back(url: String): Unit = leavesFor = valid(url)

  def onPopState(listener: () => Unit): Subscription = {
    listeners :+= listener
    Subscription.onClose { listeners = listeners.filterNot(_ eq listener) }
  }

  /** At the end of the turn: what the page shows by then goes out with it. */
  def afterPaint(body: () => Unit): Unit = afterwards = body

  def scrollTo(fragment: Option[String]): Boolean = {
    val found = fragment.map(find(container, _))
    if (found.contains(null)) false
    else {
      place = found.orNull
      isPlaceWanted = true
      true
    }
  }

  private def find(element: RemoteElement, id: String): RemoteElement | Null = {
    var found: RemoteElement | Null = if (element.attribute("id").contains(id)) element else null
    var index                       = 0
    while (found == null && index < element.count) {
      element.children(index) match {
        case child: RemoteElement => found = find(child, id)
        case _                    => ()
      }
      index += 1
    }
    found
  }

  /** The user has gone to `address`, Back or Forward or on a way that is not the page's. What the page wanted and has not
    * said yet is void.
    */
  def moved(address: String): Unit = {
    current = address
    ways += 1
    steps = Vector.empty
    leavesFor = null
    isPlaceWanted = false
    afterwards = null
    listeners.foreach { listener =>
      try listener()
      catch { case NonFatal(error) => errors.handle(error, "on popstate") }
    }
  }

  /** The end of a turn. */
  def settle(): Unit = if (afterwards != null) {
    val body = afterwards.nn
    afterwards = null
    body()
  }

  // --- the head ---------------------------------------------------------------------------------------------------------

  def update(entries: Seq[HeadEntry], htmlAttributes: Seq[(String, String)]): Unit = {
    val out = new java.lang.StringBuilder
    writeAttributes(htmlAttributes, out)
    entries.foreach { entry =>
      HostChecks.tagName(entry.tagName)
      out.append(",[")
      Json.string(entry.key, out)
      out.append(',')
      Json.string(entry.tagName, out)
      out.append(',')
      writeAttributes(entry.attributes, out)
      entry.text.foreach { text => out.append(','); Json.string(text, out) }
      out.append(']')
    }
    nextHead = out.toString
  }

  private def writeAttributes(attributes: Seq[(String, String)], out: java.lang.StringBuilder): Unit = {
    out.append('[')
    attributes.zipWithIndex.foreach { case ((name, value), index) =>
      HostChecks.attributeName(name)
      if (index > 0) out.append(',')
      Json.string(name, out)
      out.append(',')
      Json.string(value, out)
    }
    val _ = out.append(']')
  }

  def download(address: String): Unit = {
    Protocol.requireAddress(address)
    val _ = downloads += address
  }

  // --- the batch --------------------------------------------------------------------------------------------------------

  /** What the browser does before it changes the page: where it was scrolled to belongs to the entry it leaves. */
  def writeFirst(out: java.lang.StringBuilder): Unit = {
    steps.foreach { step =>
      out.append(",[").append(Protocol.Navigate).append(',')
      Json.string(step.address, out)
      out.append(',').append(if (step.replaces) 1 else 0).append(',').append(ways).append(']')
    }
    steps = Vector.empty
    if (nextHead != null && nextHead != head) {
      head = nextHead.nn
      out.append(",[").append(Protocol.Head).append(',').append(head).append(']')
    }
    nextHead = null
  }

  /** What it does when it shows what the batch changed. */
  def writeLast(out: java.lang.StringBuilder): Unit = {
    // An element that has gone again since has no number.
    val node = if (place == null) 0 else place.nn.id
    if (isPlaceWanted && (place == null || node != 0))
      out.append(",[").append(Protocol.Scroll).append(',').append(node).append(',').append(ways).append(']')
    isPlaceWanted = false
    place = null
    downloads.foreach { address =>
      out.append(",[").append(Protocol.Download).append(',')
      Json.string(address, out)
      out.append(']')
    }
    downloads.clear()
    if (leavesFor != null) {
      out.append(",[").append(Protocol.Back).append(',')
      Json.string(leavesFor.nn, out)
      out.append(',').append(ways).append(']')
      leavesFor = null
    }
  }
}

private object RemoteFrame {
  private final class Step(val address: String, val replaces: Boolean)
}
