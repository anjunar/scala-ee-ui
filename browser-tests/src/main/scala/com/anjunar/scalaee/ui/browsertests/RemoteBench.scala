package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.remote.client.{Pipe, RemoteClient}
import com.anjunar.scalaee.ui.remote.{RemoteEndpoint, RemoteUi, RemoteVisit}
import com.anjunar.scalaee.websocket.{CloseReason, Session}
import org.scalajs.dom

import scala.collection.mutable
import scala.concurrent.Future
import scala.scalajs.js

/** The connection in memory, seen from the page: what it sends arrives `latency` later, if there is a connection then. */
private final class MemorySession(deliver: String => Unit, ended: () => Unit) extends Session {
  val id                                       = "memory"
  var isOpen: Boolean                          = true
  val requestUri                               = "/ui"
  val queryString: Option[String]              = None
  val pathParameters: Map[String, String]      = Map.empty
  val userProperties: mutable.Map[String, Any] = mutable.Map.empty

  def sendText(text: String): Future[Unit] = { deliver(text); Future.unit }
  def close(): Unit                        = if (isOpen) { isOpen = false; ended() }
  def close(reason: CloseReason): Unit     = close()
}

/** A server of Scala EE UI Remote (16) and its browser in one document, with a connection in memory between them that a
  * test can delay and cut.
  */
final class RemoteBench(make: RemoteVisit => AbstractComponent) {
  private var ui                             = new RemoteUi(make)
  private var session: Option[MemorySession] = None
  private var isReachable                    = true

  /** How long a message is on its way, in milliseconds. */
  var latency: Double = 0

  /** What went to the server and what came from it. */
  val told: js.Array[String]  = js.Array()
  val heard: js.Array[String] = js.Array()

  private final class Endpoint extends RemoteEndpoint(ui)

  private def later(body: => Unit): Unit = { val _ = js.timers.setTimeout(latency)(body) }

  private def connect(opened: js.Function0[Unit], received: js.Function1[String, Unit], ended: js.Function0[Unit]): Pipe = {
    val endpoint = new Endpoint
    var isOver   = false
    val here     = new MemorySession(
      text => { heard.push(text); later(if (!isOver) received(text)) },
      () => later(if (!isOver) { isOver = true; endpoint.closed(); ended() })
    )
    if (isReachable) { session = Some(here); later(opened()) }
    else later { isOver = true; ended() }
    new Pipe {
      def send(text: String): Unit = { told.push(text); later(if (here.isOpen) endpoint.message(text, here)) }
      def close(): Unit            = here.close()
    }
  }

  /** Shows the page in `container`, which is this document or an element of it. */
  def start(container: dom.Node, delay: Double): Unit = {
    latency = delay
    new RemoteClient(dom.document, container, (opened, received, ended) => connect(opened, received, ended)).start()
  }

  /** Cuts the connection, and with `reachable = false` keeps it cut until [[reach]]. */
  def cut(reachable: Boolean): Unit = {
    isReachable = reachable
    session.foreach(_.close())
  }
  def reach(): Unit = isReachable = true

  /** The server starts anew: it knows nothing of the pages it had. */
  def restart(): Unit = {
    val old = ui
    ui = new RemoteUi(make)
    old.close()
  }

  def pages: Int = ui.size
}
