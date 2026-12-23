package com.anjunar.scalaee.ui.remote.testkit

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.{HostElement, TextAreaContent, UiEvent, Watch}
import com.anjunar.scalaee.ui.remote.{Edited, Json, PageFrame, Player, Protocol}

import scala.collection.mutable

/** What a user cannot do, or does not find. */
final class ScreenException(message: String) extends AssertionError(message)

enum Modifier {
  case Shift, Ctrl, Alt, Meta
}

/** A browser's window that shows a `LivePage`, for tests: it plays the page's batches as a browser does, and says to the
  * page what a user does here, as the browser would (ARCHITECTURE 16.9). `LivePageView` is its counterpart in a browser.
  *
  * {{{
  * screen.field("Name").enter("Ada")
  * screen.button("Save").click()
  * assert(screen.text.contains("Saved"))
  * }}}
  *
  * It has no layout and no style sheets. Everything is as large as [[ScreenElement.showAs]] says, or else as its own style
  * does; a list that shows only the rows in sight has 600 pixels for them and 32 for each. What comes in runs and is told
  * from time to time in a browser, a text while somebody types, is told at once.
  *
  * It belongs to the thread that uses it. Its batches come from another one, and whoever connects the two hands them over
  * in [[Screen.Line.look]].
  *
  * @param frame
  *   what is around the page
  */
final class Screen(line: Screen.Line, frame: PageFrame = PageFrame.None) {
  import Screen.*

  /** The element that shows the page. */
  val root: ScreenElement = new ScreenElement("main", this)

  private val player                        = new Player(root, happened, frame, new Senses)
  private var send: (String => Unit) | Null = null
  private var sent                          = 0
  private var unanswered                    = List.empty[(Int, String)]
  private var unconfirmed                   = 0
  private var inTurn                        = false
  private val happenings                    = mutable.Queue.empty[Happening]
  private var happening: Happening | Null   = null
  private var followed: String | Null       = null
  private val watches                       = mutable.LinkedHashMap.empty[Int, Watched]
  private val sizes                         = new java.util.IdentityHashMap[ScreenElement, (Double, Double)]
  private val reports                       = mutable.LinkedHashMap.empty[Int, Seq[Double]]

  private[testkit] var focused: ScreenElement | Null = null
  private var entered: String | Null                 = null // what the field had when the user came

  export root.{all, button, exists, field, html, link, one, text}

  // --- the connection ---------------------------------------------------------------------------------------------------

  /** The number of the last batch it has shown. */
  def applied: Int = player.applied

  /** Whether the page has heard and answered everything. */
  def isAnswered: Boolean = unanswered.isEmpty

  /** `send` gets what the page has not answered, and from now on everything. */
  def connect(send: String => Unit): Unit = {
    this.send = send
    unanswered.foreach((_, message) => send(message))
    report()
  }

  def disconnect(): Unit = send = null

  /** The window is closed, and nothing in it is there any more. */
  def close(): Unit = {
    send = null
    player.close()
    root.clearChildren()
  }

  /** Shows a batch. */
  def receive(batch: String): Unit = {
    inTurn = true
    val answer =
      try player.play(batch)
      finally inTurn = false
    unanswered = unanswered.filter(_._1 > answer)
    unconfirmed += Protocol.weight(batch)
    if (focused != null && !focused.nn.isThere) focused = null
    settle()
    report()
    frame.shown(isAnswered)
    if (unconfirmed >= Protocol.ConfirmAfter && send != null) {
      unconfirmed = 0
      send.nn(s"[$applied]")
    }
  }

  /** The user has gone to this address of the page's, Back or Forward. */
  def moved(address: String): Unit = {
    player.moved()
    say { out => Json.string(address, out) }
    line.answered()
  }

  /** The browser follows a link that is not the page's own, once. */
  def takeFollowed(): Option[String] = {
    val address = Option(followed)
    followed = null
    address.map(_.nn)
  }

  // --- what the user does -----------------------------------------------------------------------------------------------

  private[testkit] def look(): Unit = if (!inTurn) line.look()

  /** Does what a user does, tells it, and waits for the page's answer. */
  private def acting(does: => Unit): Unit = {
    look()
    inTurn = true
    try does
    finally inTurn = false
    settle()
    report()
    line.answered()
  }

  private def require(element: ScreenElement, what: String): Unit = {
    def refuse(why: String) = throw new ScreenException(s"Nobody can $what $element: $why")
    if (!element.isThere) refuse("the page does not show it any more.")
    if (!element.isShown) refuse("it is hidden.")
    if (element.isDisabled) refuse("it is disabled.")
  }

  private[testkit] def click(element: ScreenElement, modifiers: Seq[Modifier]): Unit = acting {
    require(element, "click")
    pressed(element, modifiers)
  }

  private[testkit] def doubleClick(element: ScreenElement, modifiers: Seq[Modifier]): Unit = acting {
    require(element, "click")
    pressed(element, modifiers)
    if (element.isThere) {
      pressed(element, modifiers)
      val _ = dispatch(new Happening("dblclick", element, Pointer(modifiers)))
    }
  }

  private def pressed(element: ScreenElement, modifiers: Seq[Modifier]): Unit = {
    val pointer = Pointer(modifiers)
    dispatch(new Happening("pointerdown", element, pointer))
    if (!dispatch(new Happening("mousedown", element, pointer)).isStopped)
      focusOn((element +: element.ancestors).find(isFocusable).orNull)
    dispatch(new Happening("pointerup", element, pointer))
    dispatch(new Happening("mouseup", element, pointer))
    clicked(element, pointer)
  }

  /** The click itself, and what the browser does with it by itself. */
  private def clicked(element: ScreenElement, pointer: Details): Unit = {
    val field  = Option.when(IsCheckable(element.kind))(element)
    val before = field.map(_.isOn("checked"))
    val others = if (element.kind == "radio") radiosOf(element).filter(_.isOn("checked")) else Nil
    field.foreach { field =>
      others.foreach(_.setProperty("checked", false))
      field.setProperty("checked", field.kind == "radio" || !before.get)
    }
    val event = dispatch(new Happening("click", element, pointer))
    if (event.isPrevented) field.foreach { field =>
      field.setProperty("checked", before.get)
      others.foreach(_.setProperty("checked", true))
    }
    else if (field.nonEmpty) { if (before.get != field.get.isOn("checked")) changed(element) }
    else {
      val at = (element +: element.ancestors).find(one => one.tagName == "a" && one.attribute("href").nonEmpty || one.tagName == "button" || one.tagName == "input" || one.tagName == "label")
      at.foreach { at =>
        if (at.tagName == "a") followed = at.attribute("href").get
        else if (at.tagName == "label") {
          val labeled = at.attribute("for").fold(at.all("input, select, textarea, button").headOption)(id => root.all(s"""[id="$id"]""").headOption)
          labeled.filterNot(_.isDisabled).foreach { field => focusOn(field); clicked(field, pointer) }
        } else {
          val form = formOf(at)
          at.attribute("type").getOrElse(if (at.tagName == "button") "submit" else "text").toLowerCase match {
            case "submit" | "image" => form.foreach(submit)
            case "reset"            => form.foreach(reset)
            case _                  => ()
          }
        }
      }
    }
  }

  private def formOf(element: ScreenElement): Option[ScreenElement] =
    element.attribute("form") match {
      case Some(id) => root.all(s"""form[id="$id"]""").headOption
      case None     => element.ancestors.find(_.tagName == "form")
    }

  private def fieldsOf(form: ScreenElement): Seq[ScreenElement] = root.all("input, select, textarea").filter(formOf(_).contains(form))

  private def submit(form: ScreenElement): Unit = {
    // The browser keeps a form back in which something is missing, and shows the user where.
    val missing =
      if (form.attribute("novalidate").nonEmpty) None
      else fieldsOf(form).find(field => field.isOn("required") && !field.isDisabled && (if (IsCheckable(field.kind)) !radiosOf(field).exists(_.isOn("checked")) else field.value.isEmpty))
    missing match {
      case Some(field) =>
        dispatch(new Happening("invalid", field, Details.None, isBubbling = false))
        focusOn(field)
      case None =>
        val event = dispatch(new Happening("submit", form, Details.None))
        if (!event.isPrevented) followed = form.attribute("action").getOrElse("")
    }
  }

  private def reset(form: ScreenElement): Unit =
    if (!dispatch(new Happening("reset", form, Details.None)).isPrevented) {
      fieldsOf(form).foreach(_.reset())
      player.resetForm(form)
    }

  private def radiosOf(field: ScreenElement): Seq[ScreenElement] = {
    val name = field.attribute("name").getOrElse("")
    if (field.kind != "radio" || name.isEmpty) Seq(field)
    else root.all("input").filter(other => other.kind == "radio" && other.attribute("name").contains(name) && formOf(other) == formOf(field))
  }

  private def changed(field: ScreenElement): Unit = {
    dispatch(new Happening("input", field, Details.None))
    val _ = dispatch(new Happening("change", field, Details.None))
  }

  private[testkit] def enter(field: ScreenElement, text: String): Unit = acting {
    require(field, "type into")
    if (!field.isField) throw new ScreenException(s"Nobody can type into $field: it is no field.")
    if (field.tagName == "select" || IsCheckable(field.kind) || IsPressed(field.kind) || field.kind == "file")
      throw new ScreenException(s"Nobody can type into $field: it takes no text.")
    if (field.isOn("readOnly") || field.attribute("readonly").nonEmpty) throw new ScreenException(s"Nobody can type into $field: it is only to be read.")
    focusOn(field)
    val content = field.textArea
    // As a browser's field holds it: with one kind of line ends, or in one line.
    val typed = TextAreaContent.normalize(text)
    if (content != null) content.nn.setValue(typed)
    else field.setProperty("value", if (field.tagName == "input") typed.replace("\n", "") else typed)
    val _ = dispatch(new Happening("input", field, Details.None))
  }

  private[testkit] def choose(field: ScreenElement, option: String): Unit = acting {
    require(field, "choose in")
    if (field.tagName != "select") throw new ScreenException(s"Nobody can choose in $field: it is no <select>.")
    val options = field.options
    val found   = options.find(_.text == option).orElse(options.find(_.valueOfOption == option))
      .getOrElse(throw new ScreenException(s"$field has no option '$option', but ${options.map(_.text).mkString("'", "', '", "'")}."))
    if (found.isDisabled) throw new ScreenException(s"Nobody can choose '$option' in $field: it is disabled.")
    focusOn(field)
    field.setProperty("value", found.valueOfOption)
    changed(field)
    entered = null
  }

  private[testkit] def press(element: ScreenElement, key: String, modifiers: Seq[Modifier]): Unit = acting {
    require(element, "press a key in")
    focusOn((element +: element.ancestors).find(isFocusable).orNull)
    val details = Details(Seq(key, sum(modifiers)))
    val event   = dispatch(new Happening("keydown", element, details))
    if (!event.isPrevented && element.isThere) (element.tagName, key) match {
      case ("input", "Enter") if !IsPressed(element.kind) =>
        leaveWith(element)
        formOf(element).foreach { form =>
          val sender = root.all("button, input").find(one => formOf(one).contains(form) && (one.kind == "submit" || one.tagName == "button" && one.attribute("type").forall(_ == "submit")))
          if (sender.isEmpty) submit(form)
          else if (!sender.get.isDisabled) clicked(sender.get, Pointer(Nil))
        }
      case ("button" | "a" | "summary", "Enter") | ("button" | "summary", " ") => clicked(element, Pointer(modifiers))
      case ("input", " ") if IsCheckable(element.kind) || IsPressed(element.kind) => clicked(element, Pointer(modifiers))
      case _ => ()
    }
    if (element.isThere) { val _ = dispatch(new Happening("keyup", element, details)) }
  }

  private[testkit] def fire(element: ScreenElement, event: String, detail: String): Unit = acting {
    if (!element.isThere) throw new ScreenException(s"The page does not show $element any more.")
    val _ = dispatch(new Happening(event, element, if (detail.isEmpty) Details.None else Details(Seq(detail)), !Straight(event)))
  }

  private[testkit] def scroll(element: ScreenElement, top: Double, left: Double): Unit = acting {
    require(element, "scroll")
    element.scrolled(top, left)
    val _ = dispatch(new Happening("scroll", element, Details(Seq(top, left)), isBubbling = false))
  }

  // --- the focus --------------------------------------------------------------------------------------------------------

  private[testkit] def goTo(element: ScreenElement): Unit = acting {
    require(element, "go to")
    focusOn(element)
  }

  private[testkit] def leave(element: ScreenElement): Unit = acting(if (focused eq element) focusOn(null))

  /** The page wants the focus there. */
  private[testkit] def moveFocus(element: ScreenElement): Unit = if (element.isThere && !element.isDisabled) focusOn(element)

  private def focusOn(next: ScreenElement | Null): Unit = if (!(focused eq next)) {
    val before = focused
    if (before != null && before.nn.isThere) {
      leaveWith(before.nn)
      focused = null
      dispatch(new Happening("blur", before.nn, Details.None, isBubbling = false))
      dispatch(new Happening("focusout", before.nn, Details.None))
    }
    focused = next
    if (next != null) {
      entered = if (next.nn.isField) next.nn.value else null
      dispatch(new Happening("focus", next.nn, Details.None, isBubbling = false))
      val _ = dispatch(new Happening("focusin", next.nn, Details.None))
    }
  }

  /** A field says that it has changed when the user leaves it, or presses Enter. */
  private def leaveWith(field: ScreenElement): Unit = {
    val before = entered
    if (before != null && (field.tagName == "input" || field.tagName == "textarea") && !IsCheckable(field.kind) && field.value != before) {
      entered = field.value
      val _ = dispatch(new Happening("change", field, Details.None))
    }
  }

  private def isFocusable(element: ScreenElement): Boolean =
    !element.isDisabled && (element.isField || element.tagName == "button" || element.tagName == "summary" ||
      element.tagName == "a" && element.attribute("href").nonEmpty || element.attribute("tabindex").nonEmpty)

  // --- events -----------------------------------------------------------------------------------------------------------

  /** Lets the event go its way, from the inside to the outside, and keeps what the page wants to hear of it. */
  private def dispatch(event: Happening): Happening = {
    val before = happening
    happening = event
    try {
      var at: ScreenElement | Null = event.target
      var isGoing                  = true
      while (at != null && isGoing) {
        event.current = at.nn
        at.nn.handlers(event.name, isWindow = false).foreach(_(event))
        at = at.nn.parent
        isGoing = event.isBubbling && !event.isStopped
      }
      if (isGoing) {
        event.current = root
        event.isAtWindow = true
        root.handlers(event.name, isWindow = true).foreach(_(event))
      }
    } finally happening = before
    if (event.way.nonEmpty) happenings += event
    event
  }

  private def happened(node: Int, rule: Int, name: String, event: UiEvent): Unit = happening.nn.way ++= Seq(node, rule)

  /** Tells what has happened, each event with its whole way. */
  private def settle(): Unit = while (happenings.nonEmpty) {
    val event = happenings.dequeue()
    say { out =>
      Json.string(event.name, out)
      out.append(',')
      array(event.details.values, out)
      event.way.foreach(number => out.append(',').append(number))
    }
  }

  /** A message: what the user has entered, and then what `what` writes. */
  private def say(what: java.lang.StringBuilder => Unit): Unit = {
    sent += 1
    val out = new java.lang.StringBuilder
    out.append('[').append(sent).append(',').append(applied).append(",[")
    var isFirst = true
    player.takeEdits(sent) { (field, edits, value) =>
      if (!isFirst) out.append(',')
      isFirst = false
      out.append(field).append(',').append(edits).append(',')
      value match {
        case edited: Edited => array(Seq(edited.start, edited.end, edited.text), out)
        case text: String   => Json.string(text, out)
        case checked        => val _ = out.append(checked)
      }
    }
    out.append("],")
    what(out)
    val message = out.append(']').toString
    unanswered = unanswered :+ (sent, message)
    unconfirmed = 0
    if (send != null) send.nn(message)
  }

  private def array(values: Seq[Any], out: java.lang.StringBuilder): Unit = {
    out.append('[')
    values.zipWithIndex.foreach { (value, index) =>
      if (index > 0) out.append(',')
      value match {
        case text: String  => Json.string(text, out)
        case number: Double if number == Math.rint(number) && math.abs(number) < 1e15 => out.append(number.toLong)
        case other         => out.append(other)
      }
    }
    val _ = out.append(']')
  }

  // --- what the page watches --------------------------------------------------------------------------------------------

  private final class Senses extends Player.Senses {
    def watch(number: Int, kind: Int, nodes: List[HostElement], numbers: List[Double]): Subscription = {
      val watched = new Watched(kind, nodes.head.asInstanceOf[ScreenElement])
      watches(number) = watched
      kind match {
        case Watch.Size | Watch.Viewport => reports(number) = sizeOf(watched)
        case Watch.NaturalWidth          => reports(number) = Seq(ColumnWidth)
        case _                           => ()
      }
      // One that asks once is over at once, and gets its answer.
      Subscription.onClose { val _ = watches.remove(number) }
    }
  }

  private def sizeOf(watched: Watched): Seq[Double] = {
    val known  = sizes.get(watched.element)
    def pixels(style: String) = watched.element.style(style).filter(_.endsWith("px")).flatMap(_.stripSuffix("px").trim.toDoubleOption)
    val width  = if (known == null) pixels("width").getOrElse(ScreenWidth) else known._1
    val height = if (known == null) pixels("height").getOrElse(if (watched.kind == Watch.Viewport) ScreenHeight else RowHeight) else known._2
    // Its viewports scroll by themselves.
    Seq(width, height, width, height) ++ (if (watched.kind == Watch.Viewport) Seq(-1.0) else Nil)
  }

  private[testkit] def resize(element: ScreenElement, width: Double, height: Double): Unit = acting {
    sizes.put(element, (width, height))
    watches.foreach((number, watched) => if ((watched.element eq element) && (watched.kind == Watch.Size || watched.kind == Watch.Viewport)) reports(number) = sizeOf(watched))
  }

  private[testkit] def see(element: ScreenElement, isInSight: Boolean): Unit = acting {
    watches.foreach((number, watched) => if ((watched.element eq element) && watched.kind == Watch.Visible) reports(number) = Seq(if (isInSight) 1.0 else 0.0))
  }

  private def report(): Unit = if (send != null && reports.nonEmpty) {
    val told = reports.toSeq
    reports.clear()
    say { out =>
      out.append('[')
      told.zipWithIndex.foreach { case ((number, values), index) =>
        if (index > 0) out.append(',')
        array(number.toDouble +: values, out)
      }
      val _ = out.append(']')
    }
  }
}

object Screen {

  /** What carries the batches here, and the messages from here. */
  trait Line {

    /** Hands over the batches that have come meanwhile ([[Screen.receive]]). Called before every look at the page. */
    def look(): Unit

    /** Waits until the page has answered what was said ([[Screen.isAnswered]]), and hands over the batches with it. */
    def answered(): Unit
  }

  private final val ScreenWidth  = 1000.0
  private final val ScreenHeight = 600.0
  private final val RowHeight    = 32.0
  private final val ColumnWidth  = 120.0

  private[testkit] val IsCheckable: String => Boolean = Set("checkbox", "radio")
  private[testkit] val IsPressed: String => Boolean   = Set("submit", "button", "reset", "image")

  /** The events that go no further than where they happen. */
  private val Straight = Set("focus", "blur", "scroll", "load", "error", "toggle", "mouseenter", "mouseleave", "pointerenter", "pointerleave")

  private final class Watched(val kind: Int, val element: ScreenElement)

  /** What an event says of itself (`Protocol`). */
  private final class Details(val values: Seq[Any])
  private object Details {
    val None: Details = new Details(Nil)
  }

  private def sum(modifiers: Seq[Modifier]): Int = modifiers.distinct.map {
    case Modifier.Shift => Protocol.Shift
    case Modifier.Ctrl  => Protocol.Ctrl
    case Modifier.Alt   => Protocol.Alt
    case Modifier.Meta  => Protocol.Meta
  }.sum

  private def Pointer(modifiers: Seq[Modifier]): Details = new Details(Seq(0, sum(modifiers), 0, 0))

  /** An event on its way, as the listeners at `current` see it. */
  private final class Happening(val name: String, val target: ScreenElement, val details: Details, val isBubbling: Boolean = true) extends UiEvent {
    val way: mutable.ArrayBuffer[Int] = mutable.ArrayBuffer.empty
    var current: ScreenElement        = target
    var isAtWindow                    = false
    var isStopped                     = false
    private var isKept                = false

    def raw: Any                      = this
    def preventDefault(): Unit        = isKept = true
    def stopPropagation(): Unit       = isStopped = true
    override def isPrevented: Boolean = isKept

    private def isKey: Boolean     = details.values.size == 2 && details.values.head.isInstanceOf[String]
    private def isPointer: Boolean = details.values.size == 4
    private def has(modifier: Int): Boolean = (isKey || isPointer) && (details.values(1).asInstanceOf[Int] & modifier) != 0

    override def key: String        = if (isKey) details.values.head.toString else ""
    override def shift: Boolean     = has(Protocol.Shift)
    override def ctrl: Boolean      = has(Protocol.Ctrl)
    override def alt: Boolean       = has(Protocol.Alt)
    override def meta: Boolean      = has(Protocol.Meta)
    override def button: Int        = if (isPointer) 0 else -1
    override def x: Double          = 0
    override def y: Double          = 0
    override def value: String      = current.property[Any]("value").fold("")(_.toString)
    override def checked: Boolean   = current.isOn("checked")
    override def detail: String     = if (details.values.size == 1) details.values.head.toString else ""
    override def scrollTop: Double  = current.scrollTop
    override def scrollLeft: Double = current.scrollLeft

    override private[ui] def isComposing: Boolean  = false
    override private[ui] def isRepeated: Boolean   = false
    override private[ui] def isOnListener: Boolean = !isAtWindow && (target eq current)
    override private[ui] def isInside(selector: String): Boolean = {
      val wanted = Selector(selector)
      (target +: target.ancestors).takeWhile(isAtWindow || _ != current).exists(wanted.matches)
    }
  }
}
