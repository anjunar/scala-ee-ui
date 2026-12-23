package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.{ConsoleErrorHandler, TurnDispatcher}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment, UiErrorHandler}
import com.anjunar.scalaee.ui.html.{DocumentHead, ElementComponent}
import com.anjunar.scalaee.ui.i18n.I18nRuntime

/** A page that runs on the server for one browser that shows it (ARCHITECTURE 16.2): its tree, its mirror, and the
  * batches. The page's UI thread is a turn at a time (12.5); each turn, whoever took it, ends with one batch at most.
  *
  * What carries the messages, a WebSocket for one, is not this module's: it `connect`s the page to the browser, hands
  * `receive` what came, and may go and come back while the page lives on (16.4). The browser's end is `LivePageView`.
  *
  * @param address
  *   where the browser is when the page opens, a path with what follows it: what `Router.router` begins with
  * @param around
  *   what every turn of the page runs in, a scope of a container's for one (11.2, `RootScope.environment`)
  * @param settled
  *   called at the end of each turn, as a part of it, after its batch has gone out: to look at what the page is now
  * @param longestText
  *   how many characters a user can enter in the fields of the page, long texts altogether; more is a
  *   [[RemoteProtocolException]] that `isTooLarge`
  */
final class LivePage(
    i18n: I18nRuntime = I18nRuntime.Identity,
    errors: UiErrorHandler = ConsoleErrorHandler,
    address: String = "/",
    around: UiEnvironment => UiEnvironment = identity,
    settled: () => Unit = () => (),
    longestText: Int = 4 * 1024 * 1024
) {
  private val tree                                = new RemoteTree(errors, address = Protocol.written(address), longestText = longestText)
  private var component: AbstractComponent | Null = null
  private var isClosed                            = false

  private val turns = new TurnDispatcher(() => if (!isClosed) { tree.flush(); settled() })

  val environment: UiEnvironment = around(new UiEnvironment(turns, errors, i18n))

  /** Since when the page has been busy with one thing, a handler's or a timer's, by `System.nanoTime`; 0 for one that is
    * not. Whoever asks does not wait for the page.
    */
  def busySince: Long = turns.busySince

  /** The thread that keeps the page busy, to look at what it does. */
  def busyThread: Option[Thread] = turns.busyThread

  /** What the page has in the head of the browser's document, its title for one; every component of the page finds it as
    * `DocumentHead.current`. It is used in the page's turn.
    */
  val head: DocumentHead = new DocumentHead

  /** Builds the page. Its first batch is the page as it stands when `content` is mounted. */
  def open(content: => AbstractComponent): Unit = environment.dispatcher.turn {
    require(component == null && !isClosed, "A remote page is opened once.")
    head.connect(tree.head)
    val made = content
    DocumentHead.provide(head)(using made)
    component = Runtime.mountRoot(made, tree.root, environment)
  }

  /** Where the browser is, as far as the page knows. */
  def currentAddress: String = environment.dispatcher.turn(tree.currentAddress)

  /** Lets the browser load the file at this address of the server's, while the page stays. */
  def download(address: String): Unit = environment.dispatcher.turn(tree.download(address))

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

  /** Whether a user can use `component` now: no control that is disabled, itself or by a field set around it. */
  def isUsable(component: ElementComponent): Boolean = environment.dispatcher.turn(component.host match {
    case element: RemoteElement => element.isUsable
    case _                      => false
  })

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

  /** Whether `text` can be the address of a page: an absolute path of the server that the browser asks, with what may
    * follow it.
    */
  def isAddress(text: String): Boolean = Protocol.isAddress(text)

  /** An address as a browser writes it: `/Käse` is `/K%C3%A4se` there. */
  def written(address: String): String = Protocol.written(address)
}
