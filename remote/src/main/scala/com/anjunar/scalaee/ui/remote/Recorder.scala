package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.{Engine, EventRule}

import scala.collection.mutable

/** What the tree changed since the last batch, and the batch (ARCHITECTURE 16.2).
  *
  * The mirror is the truth, and a batch is the difference between it and what the browser has: a node that is new goes
  * out once and whole, as it is at the end of the turn, a value that changed ten times in a turn goes out once, and what
  * came and went within the turn does not go out at all. No trees are compared. The nodes say which of them changed, and
  * only the lists of children that did are looked at.
  *
  * Since the batch is made from the mirror and not from a list of calls, a handler that throws in the middle of its work
  * leaves both sides alike: what it changed until then is in the next batch.
  *
  * @param anchors
  *   whether comments delimit the virtual components (6.3), as they do in the markup, and go out. A page needs none of
  *   them, since the browser finds every place by the node that follows; the comparison of the markup does.
  */
private[ui] final class Recorder(private[remote] val anchors: Boolean) {
  private var lastId   = Protocol.Window
  private var batches  = 0
  private var answered = 0
  private var nodes    = 0

  /** What goes out about the browser's address and the document's head. */
  private[remote] var frame: RemoteFrame | Null = null

  private val parents = mutable.ArrayBuffer.empty[RemoteElement]
  private val changes = mutable.LinkedHashSet.empty[Recorder.Change]

  /** The elements that a message can name: what the tree listens to, and what a user can fill in. */
  private val elements = new Numbered[RemoteElement]

  /** What the browser last said was in a field, where that is long: the next time it says what is new only. */
  private val longTexts = new Numbered[String]
  private var entered   = 0L

  private[remote] def longText(id: Int): String | Null = longTexts.get(id)

  /** The characters of all these texts. */
  private[remote] def longLength: Long = entered

  private[remote] def told(id: Int, text: String): Unit = {
    forgetText(id)
    if (text.length >= Protocol.LongText) {
      longTexts.put(id, text)
      entered += text.length
    }
  }

  private def forgetText(id: Int): Unit = {
    val text = longTexts.get(id)
    if (text != null) {
      entered -= text.nn.length
      longTexts.remove(id)
    }
  }

  /** The element the page goes into. The browser has it before the first batch. */
  val container: RemoteElement = {
    val element = new RemoteElement(this, "div")
    element.id = Protocol.Root
    element
  }

  /** The browser's window, for its listeners. */
  val window: RemoteElement = {
    val element = new RemoteElement(this, "window")
    element.id = Protocol.Window
    element
  }

  // The rules that the browser has, by their numbers from 1 on, and those that go with the next batch.
  private var rules    = Vector.empty[EventRule]
  private val newRules = new java.lang.StringBuilder

  /** The rule with this number, or `null` if there is none; 0 is the one that wants everything. */
  private[remote] def rule(number: Int): EventRule | Null =
    if (number == 0) EventRule.any else if (number <= rules.length) rules(number - 1) else null

  private def numberOf(rule: EventRule): Int =
    if (rule == EventRule.any) 0
    else {
      val known = rules.indexOf(rule)
      if (known >= 0) known + 1
      else {
        rules :+= rule
        newRules.append(",[").append(Protocol.Rule).append(',').append(rules.length).append(',').append(rule.flags).append(',')
          .append(rule.pace).append(',')
        Json.string(rule.ignored, newRules)
        rule.keys.foreach { key => newRules.append(','); Json.string(key, newRules) }
        newRules.append(']')
        rules.length
      }
    }

  private[remote] def changed(node: RemoteNode, kind: Int, name: String): Unit =
    if (node.id != 0) { val _ = changes.add(Recorder.Change(node, kind, name)) }

  /** That `node` listens to `event` under this rule, or does so no longer. */
  private[remote] def listening(node: RemoteElement, event: String, rule: EventRule): Unit =
    if (node.id != 0 && !rule.isNever) { val _ = changes.add(Recorder.Change(node, Protocol.Listen, event, rule)) }

  private[remote] def restructured(parent: RemoteElement): Unit = { val _ = parents += parent }

  /** The element the browser has under `id`, if the tree still has it and a message can name it. */
  private[remote] def element(id: Int): RemoteElement | Null = elements.get(id)

  // --- what the browser looks after, and what it is to do ---------------------------------------------------------------

  private val watches                       = new Numbered[Watching]
  private var lastWatch                     = 0
  private var watchesChanged                = false // or a list of children that a node of theirs may be in
  private val ended                         = mutable.ArrayBuffer.empty[Int]
  private val commands                      = mutable.ArrayBuffer.empty[Recorder.Command]

  private[remote] def watch(watching: Watching): Unit = {
    lastWatch += 1
    watching.number = lastWatch
    watches.put(lastWatch, watching)
    watchesChanged = true
  }

  private[remote] def unwatch(watching: Watching): Unit =
    if (watches.get(watching.number) eq watching) {
      watches.remove(watching.number)
      if (watching.sentWith.nonEmpty) ended += watching.number
    }

  /** What the page watches under this number, or `null` if it does not any more. */
  private[remote] def watching(number: Int): Watching | Null = watches.get(number)

  /** What scrolls twice in a turn scrolls to the last place only. */
  private[remote] def command(node: RemoteElement, command: Int, number: Double = 0): Unit = {
    if (command != Protocol.ScrollTopBy) commands.filterInPlace(other => !((other.node eq node) && other.command == command))
    commands += new Recorder.Command(node, command, number)
  }

  private def writeWatches(out: java.lang.StringBuilder): Unit = {
    ended.foreach(number => out.append(",[").append(Protocol.Watching).append(',').append(number).append(']'))
    ended.clear()
    if (watchesChanged) {
      watchesChanged = false
      var over = List.empty[Watching]
      watches.foreach { watching =>
        val ids = watching.nodes.map(_.id)
        if (ids.contains(0)) {
          // The browser has ended it with the node.
          watching.sentWith = Nil
          if (watching.once) over ::= watching
        } else if (ids != watching.sentWith) {
          watching.sentWith = ids
          open(Protocol.Watching, watching.number, out).append(',').append(watching.kind).append(ids.mkString(",[", ",", "]"))
            .append(watching.numbers.map(Engine.number).mkString(",[", ",", "]")).append(']')
        }
      }
      over.foreach(watching => watches.remove(watching.number))
    }
  }

  private def writeCommands(out: java.lang.StringBuilder): Unit = {
    commands.foreach { command =>
      if (command.node.id != 0) {
        open(Protocol.Command, command.node.id, out).append(',').append(command.command)
        if (command.number != 0) out.append(',').append(Engine.number(command.number))
        out.append(']')
      }
    }
    commands.clear()
  }

  /** The number of the last batch. */
  private[remote] def lastBatch: Int = batches

  /** How many nodes the browser has. */
  private[remote] def nodeCount: Int = nodes

  /** How far `node` is from the container, -1 for a node that is not in the page. */
  private def depth(node: RemoteNode): Int = {
    var levels                     = 0
    var current: RemoteNode | Null = node
    while (current != null && !(current eq container)) { levels += 1; current = current.nn.parentElement }
    if (current == null) -1 else levels
  }

  private def isInPage(node: RemoteNode): Boolean = (node eq window) || depth(node) >= 0

  /** The batch that brings the browser to where the mirror is and answers its message `answer`, or `null` when there is
    * nothing to say.
    */
  def batch(answer: Int): String | Null = {
    val out = new java.lang.StringBuilder(256)
    out.append('[').append(batches + 1).append(',').append(answer)
    val start = out.length
    if (frame != null) frame.nn.writeFirst(out)

    // From the outside to the inside: when a list of children is put in order, the element that holds it is where it
    // belongs, so that no node goes into one of its own.
    val restructured = parents.toArray.map { parent =>
      val change = new Recorder.Children(parent, parent.sent.nn, depth(parent))
      parent.sent = null
      change
    }.sortBy(_.depth)
    val changed = changes.toArray
    val last    = mutable.LinkedHashSet.empty[Recorder.Change] // the choices of selects
    parents.clear()
    changes.clear()

    restructured.foreach { change =>
      if (change.depth >= 0) {
        place(change, out)
        chooseAgain(change.parent, last)
      }
    }
    // What goes, goes last: by then everything it held and the page keeps has moved to its new place.
    val gone = new IntList
    restructured.foreach(change => if (change.depth >= 0) remove(change, out))
    restructured.foreach(_.before.foreach(node => if (!isInPage(node)) forget(node, gone)))

    changed.foreach { change =>
      if (change.node.id != 0 && isInPage(change.node)) change.node match {
        case element: RemoteElement
            if element.tagName == "select" && change.kind == Protocol.Property && Protocol.isInput(change.name) =>
          last += change
        case node =>
          write(change, out)
          chooseAgain(node, last)
      }
    }
    last.foreach(change => write(change, out))
    writeGone(gone, out)
    if (restructured.nonEmpty) watchesChanged = true
    writeWatches(out)
    writeCommands(out)
    if (frame != null) frame.nn.writeLast(out)
    if (newRules.length > 0) {
      out.insert(start, newRules)
      newRules.setLength(0)
    }

    if (out.length == start && answer == answered) null
    else {
      batches += 1
      answered = answer
      out.append(']').toString
    }
  }

  private def isSent(node: RemoteNode): Boolean = anchors || !node.isInstanceOf[RemoteComment]

  // --- the lists of children ------------------------------------------------------------------------------------------

  /** Brings the children that the browser has into the mirror's order: nodes it has not go in whole, and of those it has
    * as few as possible move.
    */
  private def place(change: Recorder.Children, out: java.lang.StringBuilder): Unit = {
    val parent = change.parent
    val now    = parent.children
    val stays  = Order.longestRun(change.before.filter(node => node.id != 0 && (node.parentElement eq parent)), now, parent.count)

    var next  = 0 // the number of what follows
    var index = parent.count - 1
    while (index >= 0) {
      val node = now(index)
      if (!isSent(node)) index -= 1
      else if (node.id != 0) {
        if (!stays(node)) {
          open(Protocol.Move, parent.id, out).append(',').append(next).append(',').append(node.id).append(']')
        }
        next = node.id
        index -= 1
      } else {
        // A run of new nodes goes out as one operation.
        var first = index
        var probe = index - 1
        while (probe >= 0 && (now(probe).id == 0 || !isSent(now(probe)))) {
          if (isSent(now(probe))) first = probe
          probe -= 1
        }
        open(Protocol.Insert, parent.id, out).append(',').append(next)
        var at = first
        while (at <= index) {
          if (isSent(now(at))) {
            out.append(',')
            writeNode(now(at), out)
          }
          at += 1
        }
        out.append(']')
        next = now(first).id
        index = first - 1
      }
    }
  }

  /** Takes the children away that the page has no more. Of what lies below an element that went itself nothing is said. */
  private def remove(change: Recorder.Children, out: java.lang.StringBuilder): Unit = {
    var first = true
    change.before.foreach { node =>
      if (node.id != 0 && !isInPage(node)) {
        if (first) open(Protocol.Remove, change.parent.id, out)
        first = false
        out.append(',').append(node.id)
      }
    }
    if (!first) { val _ = out.append(']') }
  }

  /** The browser drops the node and everything the mirror has below it: should it come back, it goes out as a new one. */
  private def forget(node: RemoteNode, gone: IntList): Unit =
    if (node.id != 0) {
      gone += node.id
      nodes -= 1
      node match {
        case element: RemoteElement =>
          elements.remove(element.id)
          forgetText(element.id)
          element.edits = 0
          var index = 0
          while (index < element.count) { forget(element.children(index), gone); index += 1 }
        case _ => ()
      }
      node.id = 0
    }

  private def writeGone(gone: IntList, out: java.lang.StringBuilder): Unit =
    if (gone.length > 0) {
      val ids   = gone.sorted()
      var index = 0
      out.append(",[").append(Protocol.Forget)
      while (index < ids.length) {
        var end = index
        while (end + 1 < ids.length && ids(end + 1) == ids(end) + 1) end += 1
        out.append(',').append(ids(index)).append(',').append(ids(end))
        index = end + 1
      }
      val _ = out.append(']')
    }

  /** A select's value names one of its options. When these change, the browser chooses for itself, and the page's choice
    * is said once more, after everything else.
    */
  private def chooseAgain(node: RemoteNode, last: mutable.Set[Recorder.Change]): Unit = {
    var current: RemoteNode | Null = node
    var levels                     = 0 // a text in an option in a group in a select
    while (current != null && levels < 4) {
      current.nn match {
        case select: RemoteElement if select.tagName == "select" =>
          if (Pairs.get(select.properties, "value") != null) last += Recorder.Change(select, Protocol.Property, "value")
          else if (Pairs.get(select.properties, "selectedIndex") != null)
            last += Recorder.Change(select, Protocol.Property, "selectedIndex")
          current = null
        case other =>
          current = other.parentElement
          levels += 1
      }
    }
  }

  // --- writing --------------------------------------------------------------------------------------------------------

  private def open(code: Int, id: Int, out: java.lang.StringBuilder): java.lang.StringBuilder =
    out.append(",[").append(code).append(',').append(id)

  private def writeNode(node: RemoteNode, out: java.lang.StringBuilder): Unit =
    if (node.id != 0) { val _ = out.append(node.id) }
    else {
      lastId += 1
      nodes += 1
      node.id = lastId
      out.append('[').append(lastId).append(',')
      node match {
        case text: RemoteText =>
          out.append("0,")
          Json.string(text.getText, out)
        case comment: RemoteComment =>
          out.append("1,")
          Json.string(comment.text, out)
        case element: RemoteElement =>
          Json.string(element.tagName, out)
          register(element)
          // The lists before the last that is not empty.
          val lists =
            if (element.count > 0 || element.listeners != null) 4
            else if (element.styles != null) 3
            else if (element.properties != null) 2
            else if (element.attributes != null) 1
            else 0
          if (lists > 0) writePairs(element.attributes, out)
          if (lists > 1) writePairs(element.properties, out)
          if (lists > 2) writePairs(element.styles, out)
          if (lists > 3) writeEvents(element, out)
          var index = 0
          while (index < element.count) {
            val child = element.children(index)
            if (isSent(child)) {
              out.append(',')
              writeNode(child, out)
            }
            index += 1
          }
      }
      val _ = out.append(']')
    }

  private def register(element: RemoteElement): Unit =
    if (element.listeners != null || element.isField) elements.put(element.id, element) else elements.remove(element.id)

  private def writePairs(pairs: Array[AnyRef] | Null, out: java.lang.StringBuilder): Unit =
    if (pairs == null) { val _ = out.append(",0") }
    else {
      var index = 0
      while (index < pairs.nn.length) {
        out.append(if (index == 0) ",[" else ",")
        Json.value(pairs.nn(index), out)
        index += 1
      }
      val _ = out.append(']')
    }

  private def writeEvents(element: RemoteElement, out: java.lang.StringBuilder): Unit =
    if (element.listeners == null) { val _ = out.append(",0") }
    else {
      var current = element.listeners
      var written = List.empty[Listener]
      while (current != null) {
        val listener = current.nn
        if (!listener.rule.isNever && !written.exists(other => other.event == listener.event && other.rule == listener.rule)) {
          out.append(if (written.isEmpty) ",[" else ",")
          writeListening(listener.event, listener.rule, out)
          written ::= listener
        }
        current = listener.next
      }
      val _ = out.append(if (written.isEmpty) ",0" else "]")
    }

  private def writeListening(event: String, rule: EventRule, out: java.lang.StringBuilder): Unit = {
    Json.string(event, out)
    val number = numberOf(rule)
    if (number > 0) { val _ = out.append(',').append(number) }
  }

  private def write(change: Recorder.Change, out: java.lang.StringBuilder): Unit = {
    val name = change.name
    change.node match {
      case text: RemoteText =>
        open(Protocol.Text, text.id, out).append(',')
        Json.string(text.getText, out)
      case element: RemoteElement if change.kind == Protocol.Listen =>
        register(element)
        val rule    = change.rule.nn
        val listens = element.listensTo(name, rule)
        // A rule that came and went within the turn the browser never had.
        if (!listens && rule != EventRule.any && !rules.contains(rule)) return
        open(if (listens) Protocol.Listen else Protocol.Unlisten, element.id, out).append(',')
        writeListening(name, rule, out)
      case element: RemoteElement =>
        open(change.kind, element.id, out).append(',')
        Json.string(name, out)
        out.append(',')
        val pairs = change.kind match {
          case Protocol.Attribute => element.attributes
          case Protocol.Property  => element.properties
          case _                  => element.styles
        }
        Json.value(Pairs.get(pairs, name), out)
        if (change.kind == Protocol.Property && element.edits > 0 && Protocol.isInput(name))
          out.append(',').append(element.edits)
      case comment: RemoteComment => throw new IllegalStateException(s"The comment '${comment.text}' has changed.")
    }
    val _ = out.append(']')
  }
}

private object Recorder {

  /** That `name` of `node` changed; what it is now stands in the node. */
  private final case class Change(node: RemoteNode, kind: Int, name: String, rule: EventRule | Null = null)

  /** What the browser is to do with `node`. */
  private final class Command(val node: RemoteElement, val command: Int, val number: Double)

  /** That the children of `parent` changed: what the browser has, and how deep in the page the element is. */
  private final class Children(val parent: RemoteElement, val before: Array[RemoteNode], val depth: Int)
}

/** The numbers of the nodes that go in a batch, thousands of them when a list is emptied. */
private final class IntList {
  private var values = new Array[Int](16)
  var length: Int    = 0

  def +=(value: Int): Unit = {
    if (length == values.length) values = java.util.Arrays.copyOf(values, length * 2)
    values(length) = value
    length += 1
  }

  def sorted(): Array[Int] = {
    val result = java.util.Arrays.copyOf(values, length)
    java.util.Arrays.sort(result)
    result
  }
}

/** Which nodes stay where they are when a list gets a new order. */
private object Order {

  /** A longest run of `before` that keeps its order in the first `count` nodes of `now`: whatever is not in it moves. */
  def longestRun(before: Array[RemoteNode], now: Array[RemoteNode], count: Int): RemoteNode => Boolean = {
    // The place of each node in the browser's order, 1 for the first; 0 for a node that is new here.
    var index = 0
    while (index < count) { now(index).mark = 0; index += 1 }
    index = 0
    while (index < before.length) { before(index).mark = index + 1; index += 1 }

    val places = new Array[Int](before.length)
    var length = 0
    var sorted = true
    index = 0
    while (index < count) {
      val mark = now(index).mark
      if (mark != 0) {
        if (length > 0 && places(length - 1) > mark) sorted = false
        places(length) = mark
        length += 1
      }
      index += 1
    }
    if (sorted) node => node.mark != 0
    else {
      // The longest increasing subsequence, in the time of a sort: `tails(n)` ends the best run of n + 1 places so far.
      val tails    = new Array[Int](length)
      val previous = new Array[Int](length)
      var longest  = 0
      index = 0
      while (index < length) {
        var low  = 0
        var high = longest
        while (low < high) {
          val middle = (low + high) >>> 1
          if (places(tails(middle)) < places(index)) low = middle + 1 else high = middle
        }
        previous(index) = if (low > 0) tails(low - 1) else -1
        tails(low) = index
        if (low == longest) longest += 1
        index += 1
      }
      val stays   = new Array[Boolean](before.length + 1)
      var current = if (longest > 0) tails(longest - 1) else -1
      while (current >= 0) { stays(places(current)) = true; current = previous(current) }
      node => stays(node.mark)
    }
  }
}
