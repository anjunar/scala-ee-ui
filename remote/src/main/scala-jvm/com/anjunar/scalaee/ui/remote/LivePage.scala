package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.{ConsoleErrorHandler, TurnDispatcher}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment, UiErrorHandler}
import com.anjunar.scalaee.ui.i18n.I18nRuntime

/** A page that runs on the server for one browser that shows it (ARCHITECTURE 16.2): its tree, its mirror, and the
  * batches. The page's UI thread is a turn at a time (12.5); each turn, whoever took it, ends with one batch at most.
  *
  * What carries the messages, a WebSocket for one, is not this module's: it hands `receive` what came and gets from `send`
  * what has to go. `send` runs in the page's turn, in the order of the batches, and must not wait.
  */
final class LivePage(
    send: String => Unit,
    i18n: I18nRuntime = I18nRuntime.Identity,
    errors: UiErrorHandler = ConsoleErrorHandler
) {
  private val tree                                = new RemoteTree(errors)
  private var component: AbstractComponent | Null = null
  private var isClosed                            = false

  val environment: UiEnvironment = new UiEnvironment(new TurnDispatcher(() => flush()), errors, i18n)

  /** Builds the page. Its first batch is the page as it stands when `content` is mounted. */
  def open(content: => AbstractComponent): Unit = environment.dispatcher.turn {
    require(component == null && !isClosed, "A remote page is opened once.")
    component = Runtime.mountRoot(content, tree.root, environment)
  }

  /** A message of the browser's. One that no player sends throws a [[RemoteProtocolException]] and changes nothing. */
  def receive(message: String): Unit = {
    val read = RemoteMessage.parse(message)
    environment.dispatcher.turn { if (!isClosed) tree.receive(read) }
  }

  /** Unmounts the page. Nothing is sent any more, not even that everything is gone. */
  def close(): Unit = environment.dispatcher.turn {
    if (!isClosed) {
      isClosed = true
      if (component != null) Runtime.unmount(component.nn)
      component = null
    }
  }

  private def flush(): Unit =
    if (!isClosed) {
      val batch = tree.batch()
      if (batch != null) send(batch.nn)
    }
}
