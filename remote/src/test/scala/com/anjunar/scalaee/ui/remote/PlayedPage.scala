package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.{HostElement, UiBrowser}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment, UiErrorHandler}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.ssr.SsrHostElement

import scala.collection.mutable

/** The browser of a suite: the player on the string backend's nodes, and the messages that a user's actions become. */
final class ShownPage {
  val screen       = new SsrHostElement("div")
  val player       = new Player(screen, (_, _, _) => ())
  private var sent = 0

  def html: String = screen.renderChildrenHtml()

  def idOf(component: ElementComponent): Int = component.host.asInstanceOf[RemoteElement].id

  /** The browser's node of `component`. */
  def shown(component: ElementComponent): HostElement = player.node(idOf(component)).asInstanceOf[HostElement]

  /** The user changes the field, which the page does not know yet. */
  def edited(field: ElementComponent, value: String | Boolean): Int = {
    val id = idOf(field)
    player.edit(id)
    value match {
      case checked: Boolean => shown(field).setProperty("checked", checked)
      case text: String     =>
        val content = player.textOf(id)
        if (content == null) shown(field).setProperty("value", text) else content.nn.setValue(text)
    }
    id
  }

  /** The next message: what the fields hold, and then the event. */
  def message(id: Int, event: String, fields: List[(Int, String | Boolean)] = Nil): String = {
    sent += 1
    val out = new java.lang.StringBuilder
    out.append('[').append(sent).append(',').append(player.applied).append(",[")
    fields.zipWithIndex.foreach { case ((field, value), index) =>
      if (index > 0) out.append(',')
      out.append(field).append(',').append(player.edits(field)).append(',')
      value match {
        case checked: Boolean => out.append(checked)
        case text: String     => Json.string(text, out)
      }
    }
    out.append("],").append(id).append(',')
    Json.string(event, out)
    out.append(']').toString
  }
}

/** A page and the browser that shows it, without a wire: every turn's batch is played at once. */
final class PlayedPage(anchors: Boolean = false) {
  val errors  = mutable.ArrayBuffer.empty[String]
  val batches = mutable.ArrayBuffer.empty[String]

  private val note: UiErrorHandler = (error, where) => { val _ = errors += s"$where: ${error.getMessage}" }

  val tree    = new RemoteTree(note, anchors)
  val browser = new ShownPage
  export browser.{edited, html, idOf, player, shown}

  val environment: UiEnvironment = new UiEnvironment(UiBrowser.environment().dispatcher, note)

  /** Runs `body` as a turn of the page and shows what it changed, also when it failed. */
  def turn[A](body: => A): A =
    environment.dispatcher.turn {
      try body
      finally {
        val batch = tree.batch()
        if (batch != null) {
          batches += batch.nn
          val _ = player.play(batch.nn)
        }
      }
    }

  def open[A <: AbstractComponent](component: => A): A = turn(Runtime.mountRoot(component, tree.root, environment))

  def receive(message: String): Unit = turn(tree.receive(RemoteMessage.parse(message)))

  /** The user changes the field, and the browser tells it with the event `event`. */
  def edit(field: ElementComponent, value: String | Boolean, event: String = "input"): Unit = {
    val id = edited(field, value)
    send(id, event, List((id, value)))
  }

  def click(component: ElementComponent): Unit = send(idOf(component), "click", Nil)

  def send(id: Int, event: String, fields: List[(Int, String | Boolean)]): Unit =
    receive(browser.message(id, event, fields))
}
