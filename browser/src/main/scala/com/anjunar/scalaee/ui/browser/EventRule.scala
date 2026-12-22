package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.ReadOnlyProperty

import scala.concurrent.duration.FiniteDuration
import scala.scalajs.js

/** What a listener says about its events when it begins to listen, instead of finding it out in its handler: which of
  * them it wants, and what the browser does with those at once.
  *
  * {{{
  *   on("keydown", Keys("ArrowDown", "ArrowUp").plain.ignoreInside(EventRule.Fields).prevent) { event => move(event.key) }
  *   on("click", PrimaryClick.prevent) { _ => open() }
  * }}}
  *
  * In a browser a handler could do the same with `preventDefault()` and a look at the event. A page that runs on a server
  * cannot: the browser has gone on before the handler hears of the event. The rule goes to the browser with the listener,
  * and what it refuses is not sent (ARCHITECTURE 16.3).
  *
  * A rule is a value; each of its methods returns another one.
  */
final class EventRule private[ui] (
    /** The keys the listener wants, as `KeyboardEvent.key` names them; empty for every event. */
    private[ui] val keys: List[String],
    /** The selector of the elements whose events it does not want, or `""`. */
    private[ui] val ignored: String,
    private[ui] val flags: Int,
    /** The pause of a debounced listener or the interval of a throttled one, in milliseconds. */
    private[ui] val pace: Int = 0
) {
  import EventRule.*

  private[ui] def has(flag: Int): Boolean             = (flags & flag) != 0
  private def withFlag(flag: Int): EventRule          = if (has(flag)) this else new EventRule(keys, ignored, flags | flag, pace)

  /** Only what belongs to no one else: no Ctrl, Alt or Meta, which make a shortcut, no key of an input method that is
    * composing, and nothing that a listener further inside has prevented. Shift stays allowed; `UiEvent.shift` tells it.
    */
  def plain: EventRule = withFlag(Plain)

  /** Not what comes from an element inside the listening one that matches the CSS selector, or from below such an element:
    * a text field in a table keeps its arrow keys with `ignoreInside(EventRule.Fields)`.
    */
  def ignoreInside(selector: String): EventRule =
    new EventRule(keys, if (ignored.isEmpty) selector else s"$ignored, $selector", flags, pace)

  /** Only what happens to the listening element itself, not to one inside it. */
  def onlySelf: EventRule = withFlag(OnlySelf)

  /** Not the repetitions of a key that is held. */
  def noRepeat: EventRule = withFlag(NoRepeat)

  /** The browser does not do what it does by default: follow the link, submit the form, scroll. */
  def prevent: EventRule = withFlag(Prevent)

  /** The elements around do not hear of it. */
  def stop: EventRule = withFlag(Stop)

  /** Not each of a run but its last, once `pause` has gone by without another: a search that begins when somebody stops
    * typing. The handler hears of it later, with what the event said when it happened.
    */
  def debounce(pause: FiniteDuration): EventRule = paced(Debounce, pause)

  /** The first of a run at once, then at most one in each `interval`, and the last for certain. An interval of zero lets
    * each through.
    *
    * In a page that runs on a server, what comes in long runs is throttled as it is: typing, scrolling, the pointer's
    * moves. There the next one waits for the answer to the one before too, so that a slow connection carries fewer.
    */
  def throttle(interval: FiniteDuration): EventRule = paced(Throttle, interval)

  private def paced(flag: Int, pace: FiniteDuration): EventRule = {
    require(pace.toMillis >= 0 && pace.toMillis <= Int.MaxValue, s"A listener cannot wait for $pace.")
    new EventRule(keys, ignored, flags & ~(Debounce | Throttle) | flag, pace.toMillis.toInt)
  }

  /** In a page that runs on a server: not while the page has not answered the one before. A second click on "Pay" that
    * comes before the page could disable the button does nothing. A form is sent like this always.
    *
    * In a page that runs in the browser the handler is done before a second event can happen, and the rule changes nothing.
    */
  def oneAtATime: EventRule = withFlag(OneAtATime)

  /** Not with Alt, which has a meaning of its own with the arrow keys: the way back. Ctrl and Meta stay allowed. */
  private[ui] def withoutAlt: EventRule = withFlag(NoAlt)

  /** Only with Ctrl or Meta: Ctrl+A, and on a Mac Cmd+A. */
  private[ui] def withShortcut: EventRule = withFlag(Shortcut)

  /** Only at a link of the application itself that opens in this window: a router's (`RouterLink`). */
  private[ui] def onAppLink: EventRule = withFlag(OnAppLink)

  /** Nothing has to be told: the rule is all there is ([[com.anjunar.scalaee.ui.html.EventDsl.declare]]). */
  private[ui] def silent: EventRule = withFlag(Silent)

  private[ui] def isNever: Boolean  = has(Never)
  private[ui] def prevents: Boolean = has(Prevent)
  private[ui] def stops: Boolean    = has(Stop)
  private[ui] def isSilent: Boolean = has(Silent)

  private[ui] def isDebounced: Boolean  = has(Debounce)
  private[ui] def isThrottled: Boolean  = has(Throttle)
  private[ui] def isPaced: Boolean      = pace > 0
  private[ui] def isOneAtATime: Boolean = has(OneAtATime)

  /** Whether the rule lets through what the event says of itself. */
  private[ui] def admits(event: UiEvent): Boolean =
    !isNever &&
      (keys.isEmpty || keys.contains(event.key)) &&
      (!has(Plain) || !(event.ctrl || event.alt || event.meta || event.isComposing || event.isPrevented)) &&
      (!has(Primary) || !(event.button > 0 || event.ctrl || event.alt || event.meta || event.shift || event.isPrevented)) &&
      (!has(NoRepeat) || !event.isRepeated) &&
      (!has(NoAlt) || !(event.alt || event.isComposing || event.isPrevented)) &&
      (!has(Shortcut) || event.ctrl || event.meta)

  /** Whether the rule lets through where the event comes from. Only the browser that has the elements can tell. */
  private[ui] def reaches(event: UiEvent, host: HostElement): Boolean =
    (!has(OnlySelf) || event.isOnListener) &&
      (ignored.isEmpty || !event.isInside(ignored)) &&
      (!has(OnAppLink) || host.attribute("href").exists(_.startsWith("/")) && host.attribute("target").forall(_.isEmpty))

  /** Hands the event to `handler` if a listener at `host` under this rule gets it, and does what the rule says. */
  private[ui] def at(host: HostElement)(event: UiEvent)(handler: UiEvent => Unit): Unit =
    if (admits(event) && reaches(event, host)) {
      if (prevents) event.preventDefault()
      if (stops) event.stopPropagation()
      handler(event)
    }

  override def equals(other: Any): Boolean = other match {
    case rule: EventRule => (rule eq this) || rule.flags == flags && rule.pace == pace && rule.keys == keys && rule.ignored == ignored
    case _               => false
  }
  override def hashCode: Int = ((keys.hashCode * 31 + ignored.hashCode) * 31 + flags) * 31 + pace

  override def toString: String = {
    def said(flag: Int, name: String) = if (has(flag)) name else ""
    (if (isNever) "never" else if (has(Primary)) "PrimaryClick" else if (keys.isEmpty) "any" else keys.mkString("Keys(", ", ", ")")) +
      said(Plain, ".plain") + said(OnlySelf, ".onlySelf") + said(NoRepeat, ".noRepeat") + said(OnAppLink, ".onAppLink") + said(NoAlt, ".withoutAlt") + said(Shortcut, ".withShortcut") +
      said(Debounce, s".debounce($pace ms)") + said(Throttle, s".throttle($pace ms)") + said(OneAtATime, ".oneAtATime") +
      said(Prevent, ".prevent") + said(Stop, ".stop") + (if (ignored.isEmpty) "" else s".ignoreInside($ignored)")
  }
}

object EventRule {
  private[ui] final val Plain      = 1
  private[ui] final val Primary    = 2
  private[ui] final val OnlySelf   = 4
  private[ui] final val NoRepeat   = 8
  private[ui] final val OnAppLink  = 16
  private[ui] final val Prevent    = 32
  private[ui] final val Stop       = 64
  private[ui] final val Silent     = 128
  private[ui] final val Never      = 256
  private[ui] final val Debounce   = 512
  private[ui] final val Throttle   = 1024
  private[ui] final val OneAtATime = 2048
  private[ui] final val NoAlt      = 4096
  private[ui] final val Shortcut   = 8192

  /** The rule that holds at this moment. */
  private[ui] def now(rule: EventRule | ReadOnlyProperty[EventRule]): EventRule = rule match {
    case rule: EventRule               => rule
    case changing: ReadOnlyProperty[?] => changing.asInstanceOf[ReadOnlyProperty[EventRule]].get
  }

  /** Every event, and the browser does what it always does. */
  val any: EventRule = new EventRule(Nil, "", 0)

  /** No event: what a listener says while it wants nothing. */
  val never: EventRule = new EventRule(Nil, "", Never)

  /** Every event, and the browser does not do what it does by default. */
  val prevent: EventRule = any.prevent

  /** Every event, and the elements around do not hear of it. */
  val stop: EventRule = any.stop

  /** For [[EventRule.ignoreInside]]: what a user types into or chooses in. */
  val Fields: String = "input, textarea, select, [contenteditable]:not([contenteditable=false]), [role=textbox]"

  /** For [[EventRule.ignoreInside]]: everything that has a use of its own for the arrow keys, Home and End; [[Fields]]
    * and the ARIA widgets with a keyboard model.
    */
  val Widgets: String =
    s"$Fields, [role=combobox], [role=listbox], [role=slider], [role=spinbutton], [role=menu], " +
      "[role=menubar], [role=tree], [role=grid], [role=tablist], [role=radiogroup]"
}

/** The rule of a listener that wants some keys only, by the names of `KeyboardEvent.key`: `Keys("Enter", " ").prevent`. */
object Keys {
  def apply(first: String, more: String*): EventRule = new EventRule(first :: more.toList, "", 0)
}

/** The click that means the element itself: with the main button, without a modifier, which would ask the browser for a
  * new tab or a selection, and not one that a listener further inside has prevented.
  */
val PrimaryClick: EventRule = new EventRule(Nil, "", EventRule.Primary)

/** Reads the browser's own event for [[UiEvent]], by its JavaScript shape rather than its class, so that a suite can hand
  * in a plain object. What the event does not have, and any other `raw`, reads as nothing.
  */
private[browser] object NativeEvent {

  def text(raw: Any, name: String): String = member(raw, name) match {
    case value: String => value
    case _             => ""
  }

  def number(raw: Any, name: String, default: Double): Double = member(raw, name) match {
    case value: Double => value
    case _             => default
  }

  def flag(raw: Any, name: String): Boolean = member(raw, name) == true

  def numberOfListener(raw: Any, name: String): Double = number(member(raw, "currentTarget"), name, 0)

  /** What the event's listening element holds. */
  def ofListener(raw: Any, name: String): Any = member(member(raw, "currentTarget"), name)

  /** What a `CustomEvent` tells. The `detail` of the browser's own events counts clicks. */
  def detail(raw: Any): String = member(raw, "detail") match {
    case text: String                                                                        => text
    case value if value != null && js.isUndefined(raw.asInstanceOf[js.Dynamic].selectDynamic("view")) => Engine.toJson(value)
    case _                                                                                   => ""
  }

  /** The listening element, if it is one that a program fills, else `null`. */
  def island(raw: Any): Any = {
    val listener = member(raw, "currentTarget")
    if (text(listener, "localName").indexOf('-') > 0) listener else null
  }

  /** Whether the event happened to the listening element itself; an event that does not say where it happened did. */
  def isOnListener(raw: Any): Boolean = {
    val target = member(raw, "target")
    target == null || (target.asInstanceOf[AnyRef] eq member(raw, "currentTarget").asInstanceOf[AnyRef])
  }

  /** Whether the event comes from a match of `selector`, or from below one, inside the listening element. */
  def isInside(raw: Any, selector: String): Boolean =
    !isOnListener(raw) && {
      val target = member(raw, "target").asInstanceOf[js.Dynamic]
      js.typeOf(target.selectDynamic("closest")) == "function" && {
        val found    = target.applyDynamic("closest")(selector)
        val listener = member(raw, "currentTarget")
        // A match around the listening element is not inside it, and the element itself is not either.
        // Everything is inside the window, which is no node that could be asked for.
        found != null && !js.isUndefined(found) &&
        (listener == null || member(listener, "window") == listener || js.typeOf(found.selectDynamic("contains")) != "function" ||
          !found.applyDynamic("contains")(listener.asInstanceOf[js.Any]).asInstanceOf[Boolean])
      }
    }

  /** `null` for what is not there. */
  private def member(of: Any, name: String): Any = of match {
    case found: js.Object =>
      val value = found.asInstanceOf[js.Dynamic].selectDynamic(name)
      if (js.isUndefined(value)) null else value
    case _ => null
  }
}
