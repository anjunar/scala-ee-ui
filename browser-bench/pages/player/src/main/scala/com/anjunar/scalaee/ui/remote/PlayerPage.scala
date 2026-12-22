package com.anjunar.scalaee.ui.remote

import org.scalajs.dom

/** B-R1: what a browser loads for a page that runs on a server (ARCHITECTURE 16.2): the player and the reporter, and in
  * place of the runtime's client the least that carries their messages.
  */
object PlayerPage {
  def main(args: Array[String]): Unit = {
    val socket   = new dom.WebSocket(dom.document.body.getAttribute("data-remote"))
    val reporter = new Reporter(dom.document.body, message => socket.send(message))
    socket.onmessage = message => { val _ = reporter.receive(message.data.asInstanceOf[String]) }
  }
}
