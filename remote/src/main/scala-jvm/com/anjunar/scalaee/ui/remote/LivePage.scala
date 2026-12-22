package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.{ConsoleErrorHandler, TurnDispatcher}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment, UiErrorHandler}
import com.anjunar.scalaee.ui.i18n.I18nRuntime

/** A page that runs on the server for one browser that shows it (ARCHITECTURE 16.2): its tree, its mirror, and the
  * batches. The page's UI thread is a turn at a time (12.5); each turn, whoever took it, ends with one batch at most.
  *
  * What carries the messages, a WebSocket for one, is not this module's: it `connect`s the page to the browser, hands
  * `receive` what came, and may go and come back while the page lives on (16.4). The browser's end is `LivePageView`.
  */
final class LivePage(i18n: I18nRuntime = I18nRuntime.Identity, errors: UiErrorHandler = ConsoleErrorHandler) {
  private val tree                                = new RemoteTree(errors)
  private var component: AbstractComponent | Null = null
  private var isClosed                            = false

  val environment: UiEnvironment = new UiEnvironment(new TurnDispatcher(() => if (!isClosed) tree.flush()), errors, i18n)

  /** Builds the page. Its first batch is the page as it stands when `content` is mounted. */
  def open(content: => AbstractComponent): Unit = environment.dispatcher.turn {
    require(component == null && !isClosed, "A remote page is opened once.")
    component = Runtime.mountRoot(content, tree.root, environment)
  }

  /** Takes a connection to the browser, in place of the one before. `send` gets what the browser has to show next, first
    * what it has not shown of what went out already: `applied` is the number of the last batch it has, 0 for one that
    * begins. It runs in the page's turn, in the order of the batches, and must not wait.
    *
    * Closing the subscription says that the connection is gone. A number that cannot be throws a
    * [[RemoteProtocolException]], and the page keeps the connection it has.
    */
  def connect(applied: Int)(send: String => Unit): Subscription = {
    val connection = environment.dispatcher.turn(tree.connect(applied, send))
    Subscription.onClose(environment.dispatcher.turn(connection.close()))
  }

  /** A message of the browser's. One that no player sends throws a [[RemoteProtocolException]] and changes nothing. */
  def receive(message: String): Unit = {
    val read = RemoteMessage.parse(message)
    environment.dispatcher.turn { if (!isClosed) tree.receive(read) }
  }

  /** How many nodes the browser has: what a page weighs, as far as its connection can tell. */
  def nodeCount: Int = environment.dispatcher.turn(tree.nodeCount)

  /** Unmounts the page. Nothing is sent any more, not even that everything is gone. */
  def close(): Unit = environment.dispatcher.turn {
    if (!isClosed) {
      isClosed = true
      if (component != null) Runtime.unmount(component.nn)
      component = null
    }
  }
}

object LivePage {

  /** The version of what goes over the wire. The page and the browser's end have to be of one. */
  final val Version = Protocol.Version
}
