package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.{DomHostElement, UiEvent}
import org.scalajs.dom

import scala.scalajs.js

/** Shows a `LivePage` of a server's in `container`, the browser's end of the wire (ARCHITECTURE 16.3, 16.4): plays its
  * batches, and tells it what the user does. What carries the messages is not this module's; it `connect`s the two.
  *
  * An event becomes one message, with its whole way through the page ([[Protocol]]). The browser goes that way listener by
  * listener and does not say when it is done, so that the message goes out right after it, or with the next event.
  *
  * What comes in runs waits, as its listener's rule says, and is one message with the last of the run. It never waits
  * longer than the next event that does not: the page hears everything in the order in which it happened.
  *
  * An element whose event the page has not answered after a tenth of a second gets the attribute `data-remote-waiting`
  * until it has, and `container` is `aria-busy`: for the style sheet to show.
  */
final class LivePageView(container: dom.Element, frame: PageFrame = PageFrame.None) {
  import LivePageView.*

  private var send: (String => Unit) | Null = null
  private var sent                          = 0
  private var answered                      = 0
  private var unanswered                    = List.empty[Told]
  private var unconfirmed                   = 0
  private var happening: Happening | Null   = null
  private var runs                          = List.empty[Run] // the one whose event is the latest last
  private var isComposing                   = false
  private var isSuspended                   = false
  private val settling: js.Function0[Any]   = () => settle()

  private var movedLast                     = 0 // the number of the last message with an address
  private var kept                          = 0 // of the last message whose effect is kept for the next page

  private val reports                       = new Reports
  private var isPlaying                     = false
  private var focused                       = 0 // the last message before the user moved the focus
  private var focusedAt                     = 0.0

  private[remote] val player =
    new Player(new DomHostElement(container), happened, frame, new BrowserSenses(reports.take, reports.isKnown))
  player.movesFocus = mayMoveFocus

  private var closing = List.empty[() => Unit]
  // Before the page's own listeners: an event does not know what the user typed after it.
  listen("input", useCapture = true) { event =>
    settle()
    // An island's own event does not know: something in it is composed, or nothing is.
    val composing = event.asInstanceOf[js.Dynamic].isComposing
    if (!js.isUndefined(composing)) isComposing = composing.asInstanceOf[Any] == true
  }
  listen("change", useCapture = true)(_ => settle())
  listen("compositionend", useCapture = true) { _ =>
    // The last word of an input method comes before this in one browser, after it in another.
    later(0) { isComposing = false; attempt() }
  }
  listen("focusin", useCapture = true) { _ =>
    if (!isPlaying) {
      focused = sent
      focusedAt = js.Date.now()
    }
  }
  listen("reset") { event =>
    // The browser resets the fields after the event, if nobody prevents it.
    later(0)(if (!event.defaultPrevented) player.resetForm(event.target))
  }

  /** The number of the last batch it has shown, for the connection that goes on from there. */
  def applied: Int = player.applied

  /** Goes on, or begins, over a connection to the page: `send` gets first what the page has not answered, then what the
    * user has typed since.
    */
  def connect(send: String => Unit): Unit = {
    this.send = send
    isSuspended = false
    unanswered.foreach(told => send(told.message))
    attempt()
  }

  /** The connection is gone. What the user does waits for the next one. */
  def disconnect(): Unit = send = null

  /** The user knows that the page cannot be reached. From now on a click or a key does nothing until there is a connection
    * again, so that nothing happens a minute later that nobody expects any more. What is typed is kept.
    */
  def suspend(): Unit = {
    settle()
    isSuspended = true
  }

  /** Shows a batch. One that cannot be shown throws: the page has to be loaded again. */
  def receive(batch: String): Unit = {
    settle() // what the user did, was done to what is shown now
    isPlaying = true
    val answer =
      try player.play(batch)
      finally isPlaying = false
    unconfirmed += Protocol.weight(batch)
    if (answer > answered) {
      answered = answer
      unanswered.foreach(told => if (told.number <= answer) unmark(told))
      unanswered = unanswered.filter(_.number > answer)
      if (!unanswered.exists(_.isMarked)) container.removeAttribute("aria-busy")
    }
    attempt()
    frame.shown(movedLast <= answered)
    if (unconfirmed >= Protocol.ConfirmAfter && send != null) {
      unconfirmed = 0
      send.nn(s"[${player.applied}]")
    }
  }

  /** The browser has gone to this address of the page's, Back or Forward or on a way that was not the page's own. It is
    * told, also later if there is no connection now, and what it says about the address it was at before is void.
    */
  def moved(address: String): Unit = {
    flush()
    player.moved()
    say(address, null, container, js.undefined)
    movedLast = sent
  }

  /** Tells at once what the user did, also what would wait. */
  private[ui] def flush(): Unit = {
    settle()
    goRuns()
  }

  private def goRuns(): Unit = {
    reports.go()
    runs.foreach(_.go())
  }

  /** Whether the focus may go where a batch wants it that answers this message: not if the user has moved it since the
    * message went out. What the page wants without having been asked may take it from a user who has not just moved it.
    */
  private def mayMoveFocus(answer: Int): Boolean =
    answer > focused || answer == answered && js.Date.now() - focusedAt > FocusRests

  /** What the page has answered so far is kept for the page that takes its place if this one ends; or not all of it, since
    * it is too much, and what is still shown here is all there is.
    */
  def keep(isAll: Boolean = true): Unit = kept = if (isAll) answered else 0

  /** What was kept is of no use. */
  def keepNothing(): Unit = kept = -1

  /** What this display has that a page which is built again does not know. There is nothing if the user has gone to another
    * address since.
    */
  def handOver(): Handover = {
    settle()
    new Handover(container, player, kept, movedLast <= answered)
  }

  /** Hears nothing more and says nothing more. What it shows stays. */
  def close(): Unit = {
    send = null
    happening = null
    runs.foreach(_.stop())
    runs = Nil
    reports.stop()
    unanswered.foreach(unmark)
    unanswered = Nil
    closing.foreach(_())
    closing = Nil
    player.close()
  }

  // --- events -----------------------------------------------------------------------------------------------------------

  private def listen(name: String, useCapture: Boolean = false)(handler: dom.Event => Unit): Unit = {
    val listener: js.Function1[dom.Event, Unit] = event => handler(event)
    container.addEventListener(name, listener, useCapture)
    closing ::= (() => container.removeEventListener(name, listener, useCapture))
  }

  private def happened(id: Int, number: Int, name: String, received: UiEvent): Unit = {
    val raw  = received.raw.asInstanceOf[dom.Event]
    val rule = player.rule(number)
    if (happening == null || (happening.nn.raw ne raw)) {
      settle()
      happening = new Happening(raw, name, details(received, name), player.applied)
      val _ = dom.window.setTimeout(settling, 0)
    }
    // A listener that has one at a time hears nothing while the page has not answered the one before.
    if (!rule.isOneAtATime || !unanswered.exists(_.isFrom(id, number))) {
      val pace =
        if (rule.isDebounced) -rule.pace
        else if (rule.isThrottled) rule.pace
        else if (isRun(name)) RunPace
        else 0
      happening.nn.add(pace, id, number)
    }
  }

  /** The event that was on its way has gone it to the end. */
  private def settle(): Unit = if (happening != null) {
    val event = happening.nn
    happening = null
    if (!isSuspended || isLasting(event.name)) {
      event.ways.foreach(way => if (way.pace != 0) wait(event, way))
      event.ways.foreach(way => if (way.pace == 0) {
        goRuns()
        tell(event, way)
      })
    }
  }

  /** What the event says of itself; its kind is what it has, not how it is called. */
  private def details(event: UiEvent, name: String): js.Array[js.Any] =
    if (name == "scroll") js.Array(event.scrollTop, event.scrollLeft)
    else if (event.key.nonEmpty) js.Array(event.key, modifiers(event))
    // A pointer that moves has a place and no button.
    else if (js.typeOf(event.raw.asInstanceOf[js.Dynamic].clientX) == "number") js.Array(event.button, modifiers(event), event.x, event.y)
    else {
      val detail = event.detail
      if (detail.isEmpty) js.Array() else js.Array(detail)
    }

  private def modifiers(event: UiEvent): Int =
    (if (event.shift) Protocol.Shift else 0) + (if (event.ctrl) Protocol.Ctrl else 0) +
      (if (event.alt) Protocol.Alt else 0) + (if (event.meta) Protocol.Meta else 0)

  // --- runs -------------------------------------------------------------------------------------------------------------

  /** Events of one kind from one place, of which the last counts. */
  private final class Run(val node: Int, val name: String, val pace: Int) {
    private var event: Happening | Null = null
    private var way: Way | Null         = null
    private var timer                   = 0
    private var number                  = 0 // of its last message

    def isOver: Boolean = event == null && timer == 0 && number <= answered

    def take(event: Happening, way: Way): Unit = {
      this.event = event
      this.way = way
      if (pace < 0) start(-pace) else attempt()
    }

    /** Goes, if it is time and there is somebody to hear it. */
    def attempt(): Unit = if (timer == 0 && number <= answered && send != null && !isComposing) go()

    def go(): Unit = if (event != null) {
      val event = this.event.nn
      this.event = null
      // How far something is scrolled says nothing without the heights of what is in it.
      if (name == "scroll") reports.go()
      tell(event, way.nn)
      number = sent
      stop()
      if (pace > 0) start(pace)
    }

    private def start(delay: Int): Unit = {
      stop()
      timer = later(delay) { timer = 0; LivePageView.this.attempt() }
    }

    def stop(): Unit = {
      dom.window.clearTimeout(timer)
      timer = 0
    }
  }

  private def wait(event: Happening, way: Way): Unit = {
    val node  = way.stops(0)
    val known = runs.find(run => run.node == node && run.name == event.name && run.pace == way.pace)
    val run   = if (known.isEmpty) new Run(node, event.name, way.pace) else known.get
    runs = runs.filter(other => !(other eq run)) ::: run :: Nil
    run.take(event, way)
  }

  private def attempt(): Unit = {
    reports.attempt()
    runs.foreach(_.attempt())
    runs = runs.filter(!_.isOver)
  }

  /** What the watches tell: of each the last, all of them in one message, and the next when that one is answered. */
  private final class Reports {
    private var waiting = List.empty[Report]
    private val toldIn  = js.Array[js.UndefOr[Int]]() // the number of the message with the last report of each watch
    private var timer   = 0
    private var number  = 0 // of its last message

    /** Whether the page knew the last report of `watch` when it answered this message. */
    def isKnown(watch: Int, answer: Int): Boolean =
      !waiting.exists(_.watch == watch) && toldIn(watch).fold(true)(_ <= answer)

    def take(watch: Int, numbers: js.Array[Double], isKept: Boolean): Unit = {
      waiting = waiting.filter(report => report.isKept || report.watch != watch) ::: new Report(watch, numbers, isKept) :: Nil
      // What is told at one time goes together: a table and all its rows.
      if (timer == 0) start(0)
    }

    def attempt(): Unit = if (timer == 0 && number <= answered && send != null) go()

    def go(): Unit = if (waiting.nonEmpty) {
      val told = js.Array[js.Any]()
      number = sent + 1
      waiting.foreach { report =>
        toldIn(report.watch) = number
        report.numbers.unshift(report.watch.toDouble)
        val _ = told.push(report.numbers)
      }
      waiting = Nil
      say(told, null, container, js.undefined)
      stop()
      start(RunPace)
    }

    private def start(delay: Int): Unit = timer = later(delay) { timer = 0; LivePageView.this.attempt() }

    def stop(): Unit = {
      dom.window.clearTimeout(timer)
      timer = 0
    }
  }

  // --- messages ---------------------------------------------------------------------------------------------------------

  private def tell(event: Happening, way: Way): Unit = say(event.name, way, event.element(container), event)

  /** A message about `event` that went its way, or without one about `what`, an address or reports. */
  private def say(what: js.Any, way: Way | Null, element: dom.Element, event: js.UndefOr[Happening]): Unit = {
    val fields = js.Array[js.Any]()
    player.takeEdits(sent + 1) { (id, edits, value) =>
      val told: js.Any = value match {
        case edited: Edited => js.Array[js.Any](edited.start, edited.end, edited.text)
        case value          => value.asInstanceOf[js.Any]
      }
      val _ = fields.push(id, edits, told)
    }
    sent += 1
    val applied = if (event.isEmpty) player.applied else event.get.applied
    val message = js.Array[js.Any](sent, applied, fields, what)
    if (way != null) {
      val _ = message.push(event.get.details)
      way.nn.stops.foreach(number => { val _ = message.push(number) })
    }
    val told = new Told(sent, js.JSON.stringify(message), way, element)
    unanswered = unanswered ::: told :: Nil
    if (applied == player.applied) unconfirmed = 0
    if (send != null) send.nn(told.message)
    if (if (event.isEmpty) js.typeOf(what) == "string" else !isLasting(event.get.name)) { val _ = later(ReactAfter)(if (told.number > answered) mark(told)) }
  }

  private def mark(told: Told): Unit = {
    told.isMarked = true
    told.element.setAttribute(WaitingAttribute, "")
    container.setAttribute("aria-busy", "true")
  }

  private def unmark(told: Told): Unit = if (told.isMarked) {
    told.isMarked = false
    if (!unanswered.exists(other => other.isMarked && (other.element eq told.element))) told.element.removeAttribute(WaitingAttribute)
  }

  private def later(delay: Int)(task: => Unit): Int = {
    val run: js.Function0[Any] = () => task
    dom.window.setTimeout(run, delay)
  }
}

object LivePageView {

  /** The version of what goes over the wire. The page and the browser's end have to be of one. */
  final val Version = Protocol.Version

  /** On an element that waits for the page's answer. */
  final val WaitingAttribute = "data-remote-waiting"

  /** What comes in runs of which only the last counts, whether its listener's rule says so or not. */
  private def isRun(name: String): Boolean = name match {
    case "input" | "scroll" | "wheel" | "pointermove" | "mousemove" | "touchmove" | "drag" | "dragover" | "resize" |
        "selectionchange" | "timeupdate" | "progress" => true
    case _ => false
  }

  /** What tells how something is now, not that the user wants something done. */
  private def isLasting(name: String): Boolean = name match {
    case "change" | "focus" | "blur" | "focusin" | "focusout" | "toggle" | "select" => true
    case _                                                                          => isRun(name)
  }

  /** Between two of a run, in milliseconds; on a slow connection the answer to the one before takes longer. */
  private final val RunPace = 50

  /** For how long after the user has moved the focus the page does not take it unasked, in milliseconds. */
  private final val FocusRests = 1000

  /** When a user who clicked has to see that something happens. */
  private final val ReactAfter = 100

  /** What a watch tells, which a later report of it replaces while it waits, unless it is to be kept. */
  private final class Report(val watch: Int, val numbers: js.Array[Double], val isKept: Boolean)

  /** The listeners of one pace that an event has met, from the inside to the outside: node, rule, node, rule. A negative
    * pace is the pause of a debounced listener, 0 is for those that hear each event.
    */
  private final class Way(val pace: Int) {
    val stops: js.Array[Int] = js.Array()
  }

  /** An event on its way through the page. */
  private final class Happening(val raw: dom.Event, val name: String, val details: js.Array[js.Any], val applied: Int) {
    var ways                  = List.empty[Way]
    private val inner: js.Any = raw.currentTarget.asInstanceOf[js.Any]

    def add(pace: Int, node: Int, rule: Int): Unit = {
      val known = ways.find(_.pace == pace)
      val way   = if (known.isEmpty) new Way(pace) else known.get
      if (known.isEmpty) ways = ways ::: way :: Nil
      val _ = way.stops.push(node, rule)
    }

    /** The innermost element that listens; the page as a whole for an event of the window. */
    def element(page: dom.Element): dom.Element =
      if (js.isUndefined(inner.asInstanceOf[js.Dynamic].tagName)) page else inner.asInstanceOf[dom.Element]
  }

  /** A message that the page has not answered. */
  private final class Told(val number: Int, val message: String, way: Way | Null, val element: dom.Element) {
    var isMarked = false

    def isFrom(node: Int, rule: Int): Boolean = way != null && {
      val stops = way.nn.stops
      var index = 0
      while (index < stops.length && !(stops(index) == node && stops(index + 1) == rule)) index += 2
      index < stops.length
    }
  }
}
