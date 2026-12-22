package com.anjunar.scalaee.ui.remote.client

import org.scalajs.dom

import scala.scalajs.js
import scala.scalajs.js.JSStringOps.enableJSStringOps
import scala.scalajs.js.annotation.JSGlobal
import scala.scalajs.js.special.strictEquals

/** The way to the page's server: a WebSocket, or a test's pipe. */
trait Pipe extends js.Object {
  def send(text: String): Unit
  def close(): Unit
}

/** Shows a page that lives on a server and tells it what the user does (docs/ARCHITECTURE.md 16.4). It knows elements,
  * texts, attributes and events, and nothing of an application.
  *
  * This program goes to every visitor, so it is written on the browser's own types and functions: one collection of Scala's
  * library, or one exception that is caught, would be most of it.
  *
  * @param connect
  *   opens a way to the server. Its first argument is to be called when messages can be sent, the second with each
  *   message of the server, the third when the way is gone.
  */
final class RemoteClient(
    document: dom.HTMLDocument,
    container: dom.Node,
    connect: js.Function3[js.Function0[Unit], js.Function1[String, Unit], js.Function0[Unit], Pipe]
) {
  import RemoteClient.*

  private val window = document.defaultView

  private var pipe: Pipe = null
  private var isUp              = false
  // Whether the server has answered which page this is. Until then it is not told what the user does: it would take the
  // first event it hears of for the next one.
  private var isMet             = false
  private var token             = ""
  private var losses            = 0
  private var silence           = 0

  // What the server calls each node, in the order in which both sides count them (16.3).
  private var nodes = new Native.Map[Int, dom.Node]
  private var last  = 0

  // The numbers of the last message from the server and of the last event to it, and the events that it is not done with.
  private var got    = 0
  private var said   = 0
  private var done   = 0
  private val undone = js.Array[Event]()

  // The controls whose value the server does not know yet, and the event types it wants to hear of.
  private val typed    = new Native.Set[dom.Element]
  private val listened = new Native.Set[String]

  // Events that come faster than a page can answer: of each type the newest, until the server is done with the one before.
  private val pending = new Native.Map[String, Event]
  private val waiting = new Native.Map[String, Int]

  // Where Back or Forward led to: the scroll position to restore once event `backAt` is done.
  private var backAt = 0
  private var backTo = 0.0

  def start(): Unit = {
    val changed: js.Function1[dom.Event, Unit] = event => noteTyped(event.target)
    document.addEventListener("input", changed, true)
    document.addEventListener("change", changed, true)
    // What was typed before this program ran, or what the browser filled in.
    each(controls())(control => if (isEdited(control)) of(control).edited = true)

    window.addEventListener("popstate", (event: dom.PopStateEvent) => {
      if (token != "") {
        val state = event.state.asInstanceOf[js.Dynamic]
        tell(js.Dynamic.literal(url = here).asInstanceOf[Event])
        backAt = said
        backTo = if (state != null && !js.isUndefined(state.y)) state.y.asInstanceOf[Double] else -1
      }
    })
    window.addEventListener("pagehide", (_: dom.Event) => {
      if (isUp) {
        write(js.Dynamic.literal(leave = 1))
        token = ""
        pipe.close()
      }
    })
    // Back in a page that the browser kept while another one was shown.
    window.addEventListener("pageshow", (event: dom.Event) => if (event.asInstanceOf[js.Dynamic].persisted.asInstanceOf[Boolean]) come())
    window.addEventListener("online", (_: dom.Event) => if (!isUp) come())
    window.setInterval(() => tick(), PingEvery)
    come()
  }

  private def here: String = {
    val location = window.location
    location.pathname + location.search + location.hash
  }

  // -------------------------------------------------------------------------------------------------- the connection

  private def come(): Unit =
    if (pipe == null) {
      var isOver = false
      state("connecting")
      pipe = connect(
        () => {
          isUp = true
          isMet = false
          silence = 0
          val message = js.Dynamic.literal(open = here)
          if (token != "") {
            message.token = token
            message.last = got
          }
          write(message)
        },
        text => {
          silence = 0
          if (!isOver) receive(js.JSON.parse(text).asInstanceOf[Message])
        },
        () =>
          if (!isOver) {
            isOver = true
            isUp = false
            isMet = false
            pipe = null
            state("lost")
            // Longer each time, and not for everybody at once after a restart of the server.
            val pause = Math.min(250 * Math.pow(2, losses), 15000) * (0.5 + Math.random())
            losses += 1
            window.setTimeout(() => come(), pause)
          }
      )
    }

  private def state(name: String): Unit = document.documentElement.setAttribute(StateAttribute, name)

  private def write(message: js.Any): Unit = pipe.send(js.JSON.stringify(message))

  /** Every 20 seconds: the server hears that somebody is there, and a dead connection is given up. */
  private def tick(): Unit =
    if (isUp) {
      silence += 1
      if (silence > 2) pipe.close()
      else write(js.Dynamic.literal(ping = 1))
    }

  /** A message that this program cannot follow would leave the page wrong for good: it asks for the whole page then. */
  private def receive(message: Message): Unit = {
    var isFollowed = false
    try {
      follow(message)
      isFollowed = true
    } finally
      if (!isFollowed) {
        token = ""
        if (pipe != null) pipe.close()
      }
  }

  private def follow(message: Message): Unit =
    if (isTrue(message.failed)) {
      // A page that lived a moment ago cannot be made any more: the server's own answer says why.
      if (last > 0) window.location.reload()
    } else if (isTrue(message.resumed)) {
      finish(message.done.asInstanceOf[Int])
      welcome()
    } else if (isDefined(message.n)) {
      if (isDefined(message.done)) finish(known(message.done))
      if (isDefined(message.token)) {
        token = known(message.token)
        begin(known(message.tree))
      }
      val active = document.activeElement
      val chosen = selection(active)
      if (isDefined(message.`do`)) each(known(message.`do`))(operation => operate(operation))
      keepFocus(active, chosen)
      got = known(message.n)
      write(js.Dynamic.literal(seen = got))
      if (isDefined(message.token)) {
        welcome()
        repeatEdits()
      }
      restoreScroll()
    }

  /** The page that Back or Forward led to may still load when the server is done with the event: then it is too short to
    * be scrolled there, and the next message may help, unless the user does something else by then.
    */
  private def restoreScroll(): Unit =
    if (backAt != 0 && done >= backAt) {
      if (backTo >= 0 && said == backAt) window.scrollTo(0, backTo.toInt)
      if (backTo < 0 || said != backAt || Math.abs(scrolled - backTo) < 2) backAt = 0
    }

  private def scrolled: Double = window.asInstanceOf[js.Dynamic].scrollY.asInstanceOf[Double]

  /** From here on the server is told what the user does, beginning with what it has not done yet. */
  private def welcome(): Unit = {
    losses = 0
    isMet = true
    each(undone)(event => write(event))
    state("connected")
  }

  /** The server is done with the events up to `number`. */
  private def finish(number: Int): Unit = {
    done = number
    while (undone.length > 0 && undone(0).n <= number) undone.shift()
    each(Fast) { kind =>
      if (waiting.has(kind) && known(waiting.get(kind)) <= number) {
        waiting.delete(kind)
        if (pending.has(kind)) {
          val event = known(pending.get(kind))
          pending.delete(kind)
          tell(event)
          waiting.set(kind, said)
        }
      }
    }
  }

  // ------------------------------------------------------------------------------------------------ the first tree

  // What the user has typed, taken along to the new page of a server that knows nothing of it: by the names of the
  // controls, where a name says which one is meant.
  private var edits = new Native.Map[String, Edit]

  /** Takes over the document that the server rendered, or what is left of an earlier page: what is as the tree has it
    * stays, with its focus; the rest is made.
    */
  private def begin(tree: js.Array[js.Any]): Unit = {
    edits = new Native.Map[String, Edit]
    each(controls()) { control =>
      val name = nameOf(control)
      edits.set(name, if (!edits.has(name) && isTrue(of(control).edited)) new Edit(valueOf(control), selection(control)) else null)
    }
    nodes = new Native.Map[Int, dom.Node]
    last = 0
    said = 0
    done = 0
    undone.length = 0
    typed.clear()
    waiting.clear()
    pending.clear()
    backAt = 0
    number(container)
    takeChildren(container, tree)
  }

  private def number(node: dom.Node): Unit = {
    last += 1
    nodes.set(last, node)
    of(node).number = last
  }

  private def takeChildren(parent: dom.Node, wanted: js.Array[js.Any]): Unit =
    if (parent.nodeName == "HEAD") takeHead(parent, wanted)
    else {
      var next = nextOwn(parent.firstChild)
      each(wanted) { json =>
        if (next != null && isLike(next, json)) {
          val taken = next
          next = nextOwn(taken.nextSibling)
          take(taken, json)
        } else parent.insertBefore(make(json), next)
      }
      while (next != null) {
        val gone = next
        next = nextOwn(gone.nextSibling)
        parent.removeChild(gone)
      }
    }

  /** The head is not the tree's alone, and its order means nothing: what is the tree's has a mark. */
  private def takeHead(head: dom.Node, wanted: js.Array[js.Any]): Unit = {
    val marked = new Native.Map[String, dom.Node]
    var node   = head.firstChild
    while (node != null) {
      val key = attributeOf(node, HeadMarker)
      if (key != null) marked.set(key, node)
      node = node.nextSibling
    }
    each(wanted) { json =>
      val key   = in(dictionary[String](json.asInstanceOf[js.Array[js.Any]], 1), HeadMarker)
      val found = orNull(marked.get(key))
      if (found != null && isLike(found, json)) {
        marked.delete(key)
        take(found, json)
      } else head.appendChild(make(json))
    }
    marked.forEach { (gone, _) => val _ = head.removeChild(gone) }
  }

  /** The next node that may be the tree's: the anchors of its first rendering and the document type are not. */
  private def nextOwn(from: dom.Node): dom.Node = {
    var node = from
    while (node != null && (node.nodeType == 8 || node.nodeType == 10)) {
      val passed = node
      node = passed.nextSibling
      if (passed.nodeType == 8) passed.parentNode.removeChild(passed)
    }
    node
  }

  private def attributeOf(node: dom.Node, name: String): String =
    if (node.nodeType == 1) node.asInstanceOf[dom.Element].getAttribute(name) else null

  private def isLike(node: dom.Node, json: js.Any): Boolean =
    if (js.typeOf(json) == "string") node.nodeType == 3
    else {
      val part = json.asInstanceOf[js.Array[js.Any]]
      node.nodeType == 1 && node.nodeName.toLowerCase == part(0).asInstanceOf[String].toLowerCase && {
        val wanted = dictionary[String](part, 1)
        def same(name: String): Boolean = strictEquals(attributeOf(node, name), if (has(wanted, name)) in(wanted, name) else null)
        same("id") && same("name") && same("type")
      }
    }

  private def take(node: dom.Node, json: js.Any): Unit = {
    number(node)
    if (js.typeOf(json) == "string") {
      val text = json.asInstanceOf[String]
      if (node.nodeValue != text) node.nodeValue = text
    } else {
      val part       = json.asInstanceOf[js.Array[js.Any]]
      val element    = node.asInstanceOf[dom.Element]
      val attributes = dictionary[String](part, 1)
      val properties = dictionary[js.Any](part, 4)
      each(element.asInstanceOf[js.Dynamic].getAttributeNames().asInstanceOf[js.Array[String]]) { name =>
        // An input's `value` attribute is what the server's first rendering made of its value, which is a property here.
        if (!has(attributes, name) && name != StateAttribute && !(name == "value" && element.nodeName == "INPUT")) element.removeAttribute(name)
      }
      setAttributes(element, attributes)
      if (element.nodeName != "TEXTAREA")
        takeChildren(element, if (part.length > 2 && !strictEquals(part(2), 0)) part(2).asInstanceOf[js.Array[js.Any]] else js.Array())
      setStyles(element, dictionary[String](part, 3))
      setProperties(element, properties, isNew = true)
      // What the tree says nothing of is as it is in a new element.
      if (isControl(element)) {
        val control = element.asInstanceOf[js.Dynamic]
        if (isTick(element)) { if (!has(properties, "checked")) control.checked = control.defaultChecked }
        else if (!has(properties, "value") && element.nodeName != "SELECT") control.value = control.defaultValue
        of(element).edited = false
      }
      listen(element, if (part.length > 5) part(5).asInstanceOf[String] else "")
    }
  }

  private def make(json: js.Any): dom.Node =
    js.typeOf(json) match {
      case "number" => known(nodes.get(json.asInstanceOf[Int]))
      case "string" =>
        val text = document.createTextNode(json.asInstanceOf[String])
        number(text)
        text
      case _ =>
        val part    = json.asInstanceOf[js.Array[js.Any]]
        val element = document.createElement(part(0).asInstanceOf[String])
        number(element)
        setAttributes(element, dictionary[String](part, 1))
        if (part.length > 2 && !strictEquals(part(2), 0)) each(part(2).asInstanceOf[js.Array[js.Any]])(child => element.appendChild(make(child)))
        setStyles(element, dictionary[String](part, 3))
        setProperties(element, dictionary[js.Any](part, 4), isNew = true)
        if (part.length > 5) listen(element, part(5).asInstanceOf[String])
        element
    }

  private def dictionary[A](part: js.Array[js.Any], i: Int): js.Dictionary[A] =
    (if (part.length > i && !strictEquals(part(i), 0)) part(i) else new js.Object).asInstanceOf[js.Dictionary[A]]

  /** The member that is there; `js.Dictionary` itself is wrapped into a map for less. */
  private def in[A](values: js.Dictionary[A], name: String): A = values.asInstanceOf[js.Dynamic].selectDynamic(name).asInstanceOf[A]

  private def has(values: js.Dictionary[?], name: String): Boolean = !js.isUndefined(in(values, name))

  private def namesIn(values: js.Dictionary[?]): js.Array[String] = js.Dynamic.global.Object.keys(values).asInstanceOf[js.Array[String]]

  // -------------------------------------------------------------------------------------------------- the changes

  private def operate(operation: js.Array[js.Any]): Unit = {
    val kind = operation(0).asInstanceOf[String]
    if (kind == "u" || kind == "r") {
      val url = operation(1).asInstanceOf[String]
      if (kind == "u") {
        window.history.replaceState(js.Dynamic.literal(y = scrolled), "")
        window.history.pushState(null, "", url)
      } else window.history.replaceState(window.history.state, "", url)
    } else if (kind == "y") {
      val id     = operation(1).asInstanceOf[String]
      val target = if (id == "") null else document.getElementById(id)
      if (target != null) target.scrollIntoView()
      else if (id == "") window.scrollTo(0, 0)
    } else if (kind == "-") {
      var i = 1
      while (i < operation.length) {
        val node = known(nodes.get(operation(i).asInstanceOf[Int]))
        if (node.parentNode != null) node.parentNode.removeChild(node)
        forget(node)
        i += 1
      }
    } else {
      val node = known(nodes.get(operation(1).asInstanceOf[Int]))
      if (kind == "+") {
        val before = orNull(nodes.get(operation(2).asInstanceOf[Int]))
        each(operation(3).asInstanceOf[js.Array[js.Any]])(json => node.insertBefore(make(json), before))
      } else if (kind == "t") node.nodeValue = operation(2).asInstanceOf[String]
      else {
        val element = node.asInstanceOf[dom.Element]
        if (kind == "a") setAttributes(element, dictionary[String](operation, 2))
        else if (kind == "s") setStyles(element, dictionary[String](operation, 2))
        else if (kind == "p") setProperties(element, dictionary[js.Any](operation, 2), isNew = false)
        else if (kind == "l") listen(element, operation(2).asInstanceOf[String])
        else if (kind == "f") element.asInstanceOf[dom.HTMLElement].focus()
      }
    }
  }

  private def forget(node: dom.Node): Unit = {
    if (isNumbered(node)) nodes.delete(numberOf(node))
    typed.delete(node.asInstanceOf[dom.Element])
    var child = node.firstChild
    while (child != null) {
      forget(child)
      child = child.nextSibling
    }
  }

  private def setAttributes(element: dom.Element, values: js.Dictionary[String]): Unit =
    each(namesIn(values)) { name =>
      val value = in(values, name)
      if (value == null) element.removeAttribute(name)
      else if (element.getAttribute(name) != value) element.setAttribute(name, value)
    }

  private def setStyles(element: dom.Element, values: js.Dictionary[String]): Unit =
    each(namesIn(values)) { name =>
      val style = element.asInstanceOf[dom.HTMLElement].style
      val value = in(values, name)
      if (value == null) style.removeProperty(name)
      else if (style.getPropertyValue(name) != value) style.setProperty(name, value)
    }

  /** Sets what the server wants, except for a value that the user has changed since: the server set it without knowing,
    * and hears of the user's next.
    */
  private def setProperties(element: dom.Element, values: js.Dictionary[js.Any], isNew: Boolean): Unit =
    each(namesIn(values)) { name =>
      val control = element.asInstanceOf[js.Dynamic]
      val isValue = name == "value" || name == "checked"
      val extra   = of(element)
      if (isNew || !isValue || !(typed.has(element) || isDefined(extra.told) && known(extra.told) > done)) {
        if (!strictEquals(control.selectDynamic(name), in(values, name))) control.updateDynamic(name)(in(values, name))
        if (isValue) extra.edited = false
      }
    }

  /** A node that moved has lost the focus. */
  private def keepFocus(active: dom.Element, chosen: js.Array[Int]): Unit =
    if (active != null && (document.activeElement ne active) && (document.activeElement eq document.body) && document.contains(active)) {
      active.asInstanceOf[js.Dynamic].focus(js.Dynamic.literal(preventScroll = true))
      select(active, chosen)
    }

  /** Where the caret is in the text field that has the focus; `null` in any other element. */
  private def selection(element: dom.Element): js.Array[Int] =
    if (element == null || (document.activeElement ne element)) null
    else {
      val field = element.asInstanceOf[js.Dynamic]
      if (js.typeOf(field.selectionStart) == "number") js.Array(field.selectionStart.asInstanceOf[Int], field.selectionEnd.asInstanceOf[Int])
      else null
    }

  private def select(element: dom.Element, chosen: js.Array[Int]): Unit =
    if (chosen != null) {
      val _ = element.asInstanceOf[js.Dynamic].setSelectionRange(chosen(0), chosen(1))
    }

  // ------------------------------------------------------------------------------------------------------ the user

  private def controls(): js.Array[dom.Element] =
    listed(container.asInstanceOf[dom.Element].querySelectorAll("input,textarea,select"))

  private def isControl(element: dom.Element): Boolean =
    element.nodeName == "INPUT" || element.nodeName == "TEXTAREA" || element.nodeName == "SELECT"

  private def isTick(element: dom.Element): Boolean = {
    val kind = element.asInstanceOf[js.Dynamic].`type`.asInstanceOf[String]
    element.nodeName == "INPUT" && (kind == "checkbox" || kind == "radio")
  }

  private def valueOf(element: dom.Element): js.Any = {
    val control = element.asInstanceOf[js.Dynamic]
    if (isTick(element)) control.checked else control.value
  }

  private def isEdited(element: dom.Element): Boolean = {
    val control = element.asInstanceOf[js.Dynamic]
    if (isTick(element)) !strictEquals(control.checked, control.defaultChecked)
    else if (element.nodeName == "SELECT")
      listed[js.Dynamic](control.options).asInstanceOf[js.Dynamic]
        .some(((option: js.Dynamic) => !strictEquals(option.selected, option.defaultSelected)): js.Function1[js.Dynamic, Boolean])
        .asInstanceOf[Boolean]
    else !strictEquals(control.value, control.defaultValue)
  }

  /** By its name and its form's, which two controls of a page may share: then it is not known by it. */
  private def nameOf(control: dom.Element): String = {
    val form = control.closest("form")
    control.nodeName + " " + control.getAttribute("type") + " " + control.getAttribute("name") + " " + control.id + " " +
      (if (isTick(control)) control.getAttribute("value") + " " else "") +
      (if (form == null) "" else form.id + " " + form.getAttribute("name"))
  }

  /** What the user typed into the page before the server knew it, or into the one that is lost: typed again. */
  private def repeatEdits(): Unit = {
    val found = new Native.Map[String, dom.Element]
    each(controls()) { control =>
      val name = nameOf(control)
      found.set(name, if (found.has(name)) null else control)
    }
    found.forEach { (control, name) =>
      val edit = orNull(edits.get(name))
      if (edit != null && control != null && !strictEquals(valueOf(control), edit.value)) {
        val target = control.asInstanceOf[js.Dynamic]
        if (isTick(control)) target.checked = edit.value else target.value = edit.value
        select(control, edit.chosen)
        control.dispatchEvent(new dom.Event("input", new dom.EventInit { bubbles = true }))
        control.dispatchEvent(new dom.Event("change", new dom.EventInit { bubbles = true }))
      }
    }
    edits.clear()
  }

  private def noteTyped(target: dom.EventTarget): Unit =
    target match {
      case element: dom.Element if isControl(element) =>
        typed.add(element)
        of(element).edited = true
        // The one that is not chosen any more says nothing of its own.
        if (element.asInstanceOf[js.Dynamic].`type`.asInstanceOf[String] == "radio")
          each(controls()) { other =>
            if (isTick(other) && other.getAttribute("name") == element.getAttribute("name") && (other.closest("form") eq element.closest("form")))
              typed.add(other)
          }
      case _ => ()
    }

  /** One listener for each type at the document, which sees every event before anything else does. */
  private def listen(element: dom.Element, names: String): Unit = {
    val kinds = new Native.Map[String, js.Array[String]]
    each(names.jsSplit(" ")) { name =>
      if (name != "") {
        val what = name.jsSplit("\t")
        val kind = if (markOf(what) == "") what(0) else what(0).substring(0, what(0).length - 1)
        kinds.set(kind, what)
        if (!listened.has(kind)) {
          listened.add(kind)
          // Not passive, as a wheel's or a touch's would be at the document by default: it may prevent.
          document.asInstanceOf[js.Dynamic].addEventListener(kind, hear, js.Dynamic.literal(capture = true, passive = false))
        }
      }
    }
    of(element).kinds = kinds
  }

  /** What to do about an event beside telling it: `!` its default is prevented, `/` it may be a link to follow, `?` it is
    * told for the listed keys only.
    */
  private def markOf(what: js.Array[String]): String = {
    val last = what(0).substring(what(0).length - 1)
    if (last == "!" || last == "/" || last == "?") last else ""
  }

  private val hear: js.Function1[dom.Event, Unit] = event => {
    var node: dom.Node = event.target match {
      case node: dom.Node => node
      case _              => null
    }
    // The innermost node that the server knows: a custom element may have content of its own.
    while (node != null && !isNumbered(node)) node = node.parentNode
    val target    = node
    var isWanted  = false
    var isStopped = false
    while (node != null && !isStopped) {
      val kinds = of(node).kinds
      if (isDefined(kinds) && known(kinds).has(event.`type`)) {
        val what  = known(known(kinds).get(event.`type`))
        val mark  = markOf(what)
        val isKey = what.length > 1 && what.asInstanceOf[js.Dynamic].includes(chord(event)).asInstanceOf[Boolean]
        if (mark != "?" || isKey) isWanted = true
        if (event.`type` == "submit" || isKey || mark == "!" || mark == "/" && isFollowed(node.asInstanceOf[dom.Element], event)) event.preventDefault()
      }
      isStopped = !event.bubbles
      node = node.parentNode
    }
    if (isWanted) {
      val message = details(event)
      message.on = numberOf(target)
      if (Fast.asInstanceOf[js.Dynamic].includes(event.`type`).asInstanceOf[Boolean]) {
        if (waiting.has(event.`type`)) pending.set(event.`type`, message)
        else {
          tell(message)
          waiting.set(event.`type`, said)
        }
      } else {
        // What waits happened before.
        pending.forEach { (earlier, kind) =>
          tell(earlier)
          waiting.set(kind, said)
        }
        pending.clear()
        tell(message)
      }
    }
  }

  /** The pressed key as the server names it, `EventDetails.chord`. */
  private def chord(event: dom.Event): String = {
    val key = event.asInstanceOf[js.Dynamic]
    def held(isHeld: js.Any, name: String): String = if (isTrue(isHeld)) name else ""
    if (isTrue(key.isComposing)) ""
    else {
      val name = key.key.asInstanceOf[String]
      held(key.ctrlKey, "Ctrl+") + held(key.altKey, "Alt+") + held(key.metaKey, "Meta+") +
        held(if (name.length > 1) key.shiftKey else false, "Shift+") + (if (name == " ") "Space" else name)
    }
  }

  /** Whether the application follows the link: it leads to an address of its own, here, and the click is a plain one. */
  private def isFollowed(link: dom.Element, event: dom.Event): Boolean = {
    val click = event.asInstanceOf[dom.MouseEvent]
    val to    = link.getAttribute("href")
    to != null && to.startsWith("/") && !to.startsWith("//") && !link.hasAttribute("target") && click.button == 0 && !click.ctrlKey && !click.metaKey &&
    !click.shiftKey && !click.altKey
  }

  private def details(event: dom.Event): Event = {
    val source  = event.asInstanceOf[js.Dynamic]
    val message = js.Dynamic.literal("type" -> event.`type`)
    // A member that says nothing is left out.
    def add(name: String, value: js.Any): Unit =
      if (value.asInstanceOf[js.Dynamic].unary_!.asInstanceOf[Boolean]) () else message.updateDynamic(name)(value)
    if (!event.bubbles) message.alone = 1
    if (js.typeOf(source.key) == "string") add("key", source.key)
    if (js.typeOf(source.code) == "string") add("code", source.code)
    add("button", source.button)
    add("x", source.clientX)
    add("y", source.clientY)
    add("alt", source.altKey)
    add("ctrl", source.ctrlKey)
    add("meta", source.metaKey)
    add("shift", source.shiftKey)
    add("repeat", source.repeat)
    add("composing", source.isComposing)
    if (js.typeOf(source.detail) == "object" && source.detail != null) message.data = js.JSON.stringify(source.detail)
    message.asInstanceOf[Event]
  }

  /** Tells the server an event, and with it the values that it does not know. Without a connection it waits. */
  private def tell(event: Event): Unit =
    if (token != "") {
      said += 1
      event.n = said
      val values = js.Array[js.Any]()
      typed.forEach { control =>
        if (isNumbered(control)) {
          values.push(js.Array[js.Any](numberOf(control), valueOf(control)))
          of(control).told = said
        }
      }
      typed.clear()
      if (values.length > 0) event.values = values
      undone.push(event)
      if (isMet) write(event)
    }
}

private object Native {

  /** The engine's `Map` with its own methods; `js.Map` wraps it into a collection. */
  @js.native
  @JSGlobal("Map")
  final class Map[K, V] extends js.Object {
    def get(key: K): js.UndefOr[V]                      = js.native
    def set(key: K, value: V): this.type                = js.native
    def has(key: K): Boolean                            = js.native
    def delete(key: K): Boolean                         = js.native
    def clear(): Unit                                   = js.native
    def forEach(body: js.Function2[V, K, Unit]): Unit   = js.native
  }

  @js.native
  @JSGlobal("Set")
  final class Set[A] extends js.Object {
    def add(value: A): this.type                      = js.native
    def has(value: A): Boolean                        = js.native
    def delete(value: A): Boolean                     = js.native
    def clear(): Unit                                 = js.native
    def forEach(body: js.Function1[A, Unit]): Unit    = js.native
  }
}

object RemoteClient {

  /** An event to the server: its number, where it was, its type and what it says. */
  trait Event extends js.Object {
    var n: Int
    var on: Int
    var values: js.Array[js.Any]
  }

  /** A message of the server (16.3). */
  trait Message extends js.Object {
    val n: js.UndefOr[Int]
    val done: js.UndefOr[Int]
    val token: js.UndefOr[String]
    val tree: js.UndefOr[js.Array[js.Any]]
    val `do`: js.UndefOr[js.Array[js.Array[js.Any]]]
    val resumed: js.UndefOr[Boolean]
    val failed: js.UndefOr[Boolean]
  }

  /** What this program keeps at a node. */
  private trait Extra extends js.Object {
    var number: js.UndefOr[Int]
    var kinds: js.UndefOr[Native.Map[String, js.Array[String]]]
    // The last event that told the value, and whether the user has changed it since the server set it.
    var told: js.UndefOr[Int]
    var edited: js.UndefOr[Boolean]
  }

  private final class Edit(val value: js.Any, val chosen: js.Array[Int])

  private final val StateAttribute = "data-ui-remote"
  private final val HeadMarker     = "data-ui-head"
  private final val PingEvery      = 20000

  private val Fast = js.Array("scroll", "mousemove", "pointermove", "touchmove", "wheel", "drag", "dragover", "resize", "timeupdate")

  private def of(node: dom.Node): Extra = {
    val keep = node.asInstanceOf[js.Dynamic]
    if (js.isUndefined(keep.uiRemote)) keep.uiRemote = new js.Object
    keep.uiRemote.asInstanceOf[Extra]
  }

  private def isDefined(value: Any): Boolean = !js.isUndefined(value)
  private def listed[A](values: js.Any): js.Array[A] = js.Dynamic.global.Array.from(values).asInstanceOf[js.Array[A]]

  /** `Array.prototype.forEach`, where Scala's would bring its collections along. */
  private def each[A](values: js.Array[A])(body: js.Function1[A, Unit]): Unit = {
    val _ = values.asInstanceOf[js.Dynamic].forEach(body)
  }

  private def isTrue(value: js.Any): Boolean = strictEquals(value, true)

  /** A value that was asked for before, without the exception that `get` has ready. */
  private def known[A](value: js.UndefOr[A]): A = value.asInstanceOf[A]
  private def orNull[A](value: js.UndefOr[A]): A = (if (js.isUndefined(value)) null else value).asInstanceOf[A]

  private def isNumbered(node: dom.Node): Boolean = isDefined(of(node).number)
  private def numberOf(node: dom.Node): Int       = known(of(node).number)
}
