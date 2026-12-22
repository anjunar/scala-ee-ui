package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.{DomHostElement, HostElement}
import org.scalajs.dom

import scala.scalajs.js

/** B-R1: what a browser loads for a page that runs on a server (ARCHITECTURE 16.2): the player, and in place of the
  * runtime's client the least that carries its messages.
  */
object PlayerPage {
  def main(args: Array[String]): Unit = {
    val socket = new dom.WebSocket(dom.document.body.getAttribute("data-remote"))
    var sent   = 0

    lazy val player: Player = new Player(
      new DomHostElement(dom.document.body),
      (id, event, _) => {
        val fields = js.Array[js.Any]()
        if (event == "input" || event == "change") {
          val field = player.node(id).asInstanceOf[HostElement]
          player.edit(id)
          fields.push(id, player.edits(id), field.property[js.Any]("value").getOrElse(""))
        }
        sent += 1
        socket.send(js.JSON.stringify(js.Array[js.Any](sent, player.applied, fields, id, event)))
      }
    )
    socket.onmessage = message => { val _ = player.play(message.data.asInstanceOf[String]) }
  }
}
