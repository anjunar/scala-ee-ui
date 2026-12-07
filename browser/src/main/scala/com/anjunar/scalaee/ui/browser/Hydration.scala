package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.ui.component.HostNode
import org.scalajs.dom

import scala.collection.mutable.ArrayBuffer

// Hydration (ARCHITECTURE 7.6): the stream of the server's nodes is state of the browser's hosts. A `ClaimStream` is
// what a `HydratingCursor` of 1.1.7 held, its next node, the end of its range, its mode and its session, and it claims
// by the same rules; the code moved, it was not rewritten. An adopted element holds one over its children, an adopted
// anchor range one over the nodes between its anchors. Nothing else changed: whitespace is skipped for elements and
// comments and never for text, the empty-text anchor becomes a text node, the head is matched by tag, a fault names the
// path and the surroundings, and the session checks every stream when it completes.

/** One hydration, or the isolated part of one that a boundary owns. Streams register with it; when it completes it
  * checks that each claimed everything, and then runs the callbacks registered for the end of hydration, after the
  * enclosing session's.
  */
final class HydrationSession private[ui] (enclosing: HydrationSession | Null) {
  private val streams   = ArrayBuffer.empty[ClaimStream]
  private val callbacks = ArrayBuffer.empty[() => Unit]
  private var completed = false
  private var activated = false
  private var cancelled = false

  def isCompleted: Boolean = completed

  /** Whether mounts still claim server nodes. */
  def isOpen: Boolean = !completed && !cancelled

  private[browser] def register(stream: ClaimStream): Unit =
    if (completed || cancelled)
      throw new IllegalStateException("Another claim stream was created after hydration completed.")
    else streams += stream

  def afterComplete(callback: () => Unit): Unit =
    if (cancelled) ()
    else if (activated) callback()
    else callbacks += callback

  def cancel(): Unit = {
    cancelled = true
    callbacks.clear()
    streams.clear()
  }

  private def activate(): Unit =
    if (!cancelled) {
      activated = true
      val pending = callbacks.toVector
      callbacks.clear()
      pending.foreach(callback => if (!cancelled) callback())
    }

  def complete(): Unit =
    if (!completed) {
      streams.toVector.foreach(_.assertFullyClaimed())
      completed = true
      streams.clear()
      if (enclosing != null) enclosing.afterComplete(() => activate())
      else activate()
    }
}

/** The anchors of a range claimed from the server, the stream over the nodes between them, and, for a range adopted
  * without validation, those nodes.
  */
final class ClaimedRange private[browser] (
    val start: dom.Comment,
    val end: dom.Comment,
    val inner: ClaimStream,
    val adopted: Seq[HostNode]
)

/** The server's nodes below one parent, from `nextNode` to `stopBefore`, in document order. */
final class ClaimStream private (
    parent: dom.Node,
    private var nextNode: Option[dom.Node],
    stopBefore: Option[dom.Node],
    mode: HydrationMode,
    val session: HydrationSession
) {

  session.register(this)

  private var finished = false

  /** Whether a mount into this stream's place claims the next node: while the hydration is open and the first
    * composition of the stream's owner lasts.
    */
  def isOpen: Boolean = !finished && session.isOpen

  /** The owner's first composition is over (1.x `DynamicMountPoint.finishInitialComposition`): what is mounted into its
    * place from now on is inserted. The session still checks, when it completes, that the stream claimed everything.
    */
  private[browser] def finish(): Unit = finished = true

  /** The rest of the range belongs to the caller, which claims it itself or not at all: a textarea's content, a
    * boundary's range.
    */
  private[ui] def takeRest(): Unit = nextNode = stopBefore

  /** A stream at this one's position in a boundary's local session (1.x `withHydrationBoundary`). From then on the copy
    * owns the complete remaining range, on success and on recovery.
    */
  private[browser] def isolate(local: HydrationSession): ClaimStream = {
    val copy = new ClaimStream(parent, nextNode, stopBefore, mode, local)
    nextNode = stopBefore
    copy
  }

  def claimElement(tag: String): dom.Element = {
    val node =
      if (mode == HydrationMode.Head) takeExpectedElementInHead(tag)
      else take(skipWhitespace = true)

    node match {
      case element: dom.Element if element.tagName.equalsIgnoreCase(tag) => element

      case element: dom.Element =>
        throw hydrationFault("Element tag does not match.", expected = s"<$tag>", found = Some(element))

      case other =>
        throw hydrationFault("DOM node type does not match.", expected = s"<$tag>", found = Some(other))
    }
  }

  /** The stream over a claimed element's children; `<head>` is matched by tag. */
  private[browser] def sub(element: dom.Element): ClaimStream =
    new ClaimStream(
      parent = element,
      nextNode = Option(element.firstChild),
      stopBefore = None,
      mode = if (element.tagName.equalsIgnoreCase("head")) HydrationMode.Head else HydrationMode.Strict,
      session = session
    )

  private def takeExpectedElementInHead(tag: String): dom.Node = {
    var current = nextNode

    while (current.nonEmpty && !stopBefore.contains(current.get)) {
      current.get match {
        case element: dom.Element if element.tagName.equalsIgnoreCase(tag) =>
          nextNode = Option(element.nextSibling).filter(next => !stopBefore.contains(next))
          return element

        case _ =>
          current = Option(current.get.nextSibling)
      }
    }

    throw hydrationFault("No matching element was found in <head>.", expected = s"<$tag>", found = nextNode)
  }

  def claimText(): dom.Text = {
    val node = take(skipWhitespace = false)
    node match {
      case text: dom.Text => text

      // An empty text node left an anchor comment behind during SSR, because an empty text serializes to nothing at
      // all. Swap it for the text node the client tree expects.
      case comment: dom.Comment if comment.data == HtmlText.EmptyAnchorLabel =>
        val text = parent.ownerDocument.createTextNode("")
        HostMutationGuard.checkDom(parent, destructive = false)
        HostMutationGuard.checkDom(comment, destructive = true)
        comment.parentNode.replaceChild(text, comment)
        text

      case other =>
        throw hydrationFault("DOM node type does not match.", expected = "TextNode", found = Some(other))
    }
  }

  def claimComment(): dom.Comment = {
    val node = take(skipWhitespace = true)
    node match {
      case comment: dom.Comment => comment
      case other                =>
        throw hydrationFault("DOM node type does not match.", expected = "CommentNode", found = Some(other))
    }
  }

  /** The range of a virtual component: its anchors, and a stream over what lies between them. Adopted without validation
    * when `adopt`: the nodes between the anchors then belong to the component, so that they disappear when it is
    * replaced (see [[HydrationMode.Adopt]]).
    */
  def range(label: String, adopt: Boolean): ClaimedRange = {
    val startNode = takeComment(s"ui:$label:start")
    val endNode   = findEnd(startNode, s"ui:$label:end")

    nextNode = Option(endNode.nextSibling)

    val inner =
      new ClaimStream(
        parent = parent,
        nextNode = Option(startNode.nextSibling).filter(_ != endNode),
        stopBefore = Some(endNode),
        mode = if (adopt) HydrationMode.Adopt else HydrationMode.Strict,
        session = session
      )

    val adoptedNodes =
      if (!adopt) Nil
      else {
        val buffer  = ArrayBuffer.empty[HostNode]
        var current = startNode.nextSibling
        while (current != null && current != endNode) {
          buffer += DomNodes.wrap(current)
          current = current.nextSibling
        }
        buffer.toSeq
      }

    new ClaimedRange(startNode, endNode, inner, adoptedNodes)
  }

  /** The next server node. `skipWhitespace` passes over whitespace-only text nodes, which stand for no component: an
    * element or comment claim skips them the way the root start and the unclaimed check do. A text claim never does --
    * a whitespace-only text node may be exactly the text the client built.
    */
  private def take(skipWhitespace: Boolean): dom.Node =
    nextNode match {
      case Some(node) if stopBefore.contains(node) =>
        throw hydrationFault(
          "The end of the current virtual range has been reached.",
          expected = "another DOM node before the range end anchor",
          found = Some(node)
        )

      // Stands for no node of its own -- see HtmlText.Boundary -- so it is skipped exactly like inter-element
      // whitespace, never returned as a node any claim call would consume.
      case Some(comment: dom.Comment) if comment.data == HtmlText.BoundaryLabel =>
        nextNode = Option(comment.nextSibling).filter(next => !stopBefore.contains(next))
        take(skipWhitespace)

      case Some(text: dom.Text) if skipWhitespace && ClaimStream.isIgnorableWhitespace(text) =>
        nextNode = Option(text.nextSibling).filter(next => !stopBefore.contains(next))
        take(skipWhitespace)

      case Some(node) =>
        nextNode = Option(node.nextSibling).filter(next => !stopBefore.contains(next))
        node

      case None =>
        throw hydrationFault("There is no further DOM node.", expected = "another DOM node", found = None)
    }

  private def takeComment(expected: String): dom.Comment = {
    val node = take(skipWhitespace = true)
    node match {
      case comment: dom.Comment if comment.data == expected => comment

      case comment: dom.Comment =>
        throw hydrationFault("Comment anchor does not match.", expected = s"<!--$expected-->", found = Some(comment))

      case other =>
        throw hydrationFault("DOM node type does not match.", expected = s"<!--$expected-->", found = Some(other))
    }
  }

  private def findEnd(start: dom.Comment, expected: String): dom.Comment = {
    var current = start.nextSibling
    var depth   = 0

    while (current != null) {
      current match {
        case comment: dom.Comment if comment.data.endsWith(":start") =>
          depth += 1

        case comment: dom.Comment if comment.data == expected && depth == 0 =>
          return comment

        case comment: dom.Comment if comment.data.endsWith(":end") && depth > 0 =>
          depth -= 1

        case _ =>
          ()
      }

      current = current.nextSibling
    }

    throw hydrationFault("End anchor was not found.", expected = s"<!--$expected-->", found = Option(start.nextSibling))
  }

  private def hydrationFault(reason: String, expected: String, found: Option[dom.Node]): IllegalStateException =
    new IllegalStateException(
      s"""Hydration fault: $reason
         |Expected: $expected
         |Found: ${found.map(describeNode).getOrElse("<no further DOM node>")}
         |Parent: ${describePath(parent)}
         |Context:
         |${describeContext(found)}
         |
         |Note: the SSR HTML and the client component tree differ at this position.""".stripMargin
    )

  private[browser] def assertFullyClaimed(): Unit =
    // Adopt: the range was deliberately adopted without validation, so "unclaimed" is normal there rather than an
    // error.
    if (mode == HydrationMode.Strict) {
      firstUnclaimedNode.foreach { node =>
        throw hydrationFault(
          "Server-rendered nodes were not claimed by the client component tree.",
          expected = "end of the current hydration range",
          found = Some(node)
        )
      }
    }

  private def firstUnclaimedNode: Option[dom.Node] = {
    var current = nextNode

    while (current.nonEmpty && ClaimStream.isIgnorableWhitespace(current.get)) {
      current = Option(current.get.nextSibling).filter(next => !stopBefore.contains(next))
    }

    current.filter(node => !stopBefore.contains(node))
  }

  private def describeContext(focus: Option[dom.Node]): String = {
    val contextParent = focus.flatMap(node => Option(node.parentNode)).getOrElse(parent)
    val children      = contextParent.childNodes
    val focusIndex    = focus.map(indexOfChild(contextParent, _)).getOrElse(-1)
    val start         =
      if (focusIndex >= 0) math.max(0, focusIndex - 2)
      else math.max(0, children.length - 5)
    val end =
      if (focusIndex >= 0) math.min(children.length, focusIndex + 3)
      else children.length

    if (children.length == 0) "  <no child nodes>"
    else {
      val lines = new StringBuilder
      var index = start

      while (index < end) {
        val node   = children.item(index)
        val marker = if (focus.contains(node)) ">" else " "
        lines.append(s"  $marker [$index] ${describeNode(node)}")
        if (index < end - 1) lines.append('\n')
        index += 1
      }

      if (lines.isEmpty) "  <no child nodes>" else lines.toString()
    }
  }

  private def indexOfChild(parent: dom.Node, child: dom.Node): Int = {
    val children = parent.childNodes
    var index    = 0

    while (index < children.length) {
      if (children.item(index) == child) return index
      index += 1
    }

    -1
  }

  private def describePath(node: dom.Node): String = {
    val parts   = ArrayBuffer.empty[String]
    var current = Option(node)

    while (current.nonEmpty && current.get.nodeType != dom.Node.DOCUMENT_NODE) {
      parts.insert(0, describePathPart(current.get))
      current = Option(current.get.parentNode)
    }

    if (parts.isEmpty) describeNode(node) else parts.mkString(" > ")
  }

  private def describePathPart(node: dom.Node): String =
    node match {
      case element: dom.Element =>
        val idPart =
          Option(element.getAttribute("id")).filter(_.nonEmpty).map(id => s"#$id").getOrElse("")
        val classPart =
          Option(element.getAttribute("class"))
            .map(_.trim)
            .filter(_.nonEmpty)
            .map(_.split("\\s+").take(3).mkString(".", ".", ""))
            .getOrElse("")

        s"${element.tagName.toLowerCase}$idPart$classPart"

      case _ =>
        node.nodeName
    }

  private def describeNode(node: dom.Node): String =
    node match {
      case element: dom.Element =>
        val tag       = element.tagName.toLowerCase
        val idPart    = attributePart(element, "id")
        val classPart = attributePart(element, "class")
        s"<$tag$idPart$classPart>"

      case text: dom.Text =>
        s"""TextNode("${clip(text.data)}")"""

      case comment: dom.Comment =>
        s"<!--${clip(comment.data)}-->"

      case _ =>
        node.nodeName
    }

  private def attributePart(element: dom.Element, name: String): String =
    Option(element.getAttribute(name))
      .map(_.trim)
      .filter(_.nonEmpty)
      .map(value => s""" $name="${clip(value)}"""")
      .getOrElse("")

  private def clip(value: String, maxLength: Int = 120): String = {
    val normalized = value.replaceAll("\\s+", " ").trim
    if (normalized.length <= maxLength) normalized
    else normalized.take(maxLength - 1) + "…"
  }
}

object ClaimStream {

  /** The stream over a container's server-rendered children, from its first node that is not whitespace. */
  private[browser] def root(container: dom.Element, session: HydrationSession): ClaimStream =
    new ClaimStream(container, firstHydratableChild(container), None, HydrationMode.Strict, session)

  /** The stream for the hydration of a whole document. It sits above `<html>`, so the root component claims that element
    * and its children claim `<head>` and `<body>`. Everything else the document carries -- the doctype, comments before
    * or after the document element -- belongs to no component and is skipped.
    */
  private[browser] def root(document: dom.Document, session: HydrationSession): ClaimStream =
    new ClaimStream(document, Option(document.documentElement), None, HydrationMode.Strict, session)

  private def firstHydratableChild(parent: dom.Node): Option[dom.Node] = {
    var current = parent.firstChild

    while (current != null && isIgnorableWhitespace(current)) {
      current = current.nextSibling
    }

    Option(current)
  }

  private def isIgnorableWhitespace(node: dom.Node): Boolean =
    (node.nodeType == dom.Node.TEXT_NODE && node.textContent.trim.isEmpty) ||
      (node.nodeType == dom.Node.COMMENT_NODE && node.textContent == HtmlText.BoundaryLabel)
}
