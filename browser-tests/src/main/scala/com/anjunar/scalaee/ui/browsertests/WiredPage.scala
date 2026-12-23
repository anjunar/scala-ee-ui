package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.ui.browser.UiBrowser
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.html.DocumentHead
import com.anjunar.scalaee.ui.remote.{LivePageView, RemoteMessage, RemoteTree}
import org.scalajs.dom

import scala.scalajs.js

/** `page` as one that runs on a server and that a player shows in `container` (ARCHITECTURE 16.3), beyond a wire that takes
  * `delay` milliseconds each way.
  */
private[browsertests] final class WiredPage(container: dom.Element, delay: Int)(page: => AbstractComponent) {
  val environment: UiEnvironment = UiBrowser.environment()
  val view                       = new LivePageView(container)
  private val tree               = new RemoteTree(environment.errors)
  private var wire               = 0 // the number of the connection: what is on its way when it is cut never comes

  /** What went to the server, and what came. */
  val messages: js.Array[String] = js.Array()
  val batches: js.Array[String]  = js.Array()

  turn {
    val head = new DocumentHead
    head.connect(tree.head)
    val made = page
    DocumentHead.provide(head)(using made)
    val _ = Runtime.mountRoot(made, tree.root, environment)
  }
  join()

  /** Something happens on the server without the user. */
  def turn(body: => Unit): Unit = environment.dispatcher.turn { body; tree.flush() }

  private def later(task: => Unit): Unit = {
    val now = wire
    val _   = dom.window.setTimeout(() => if (now == wire) task, delay)
  }

  def join(): Unit = {
    turn { val _ = tree.connect(view.applied, batch => later { batches.push(batch); view.receive(batch) }) }
    view.connect(message => { messages.push(message); later(turn(tree.receive(RemoteMessage.parse(message)))) })
  }

  /** The connection is gone, with everything that is on its way. */
  def cut(): Unit = {
    wire += 1
    view.disconnect()
  }
}
