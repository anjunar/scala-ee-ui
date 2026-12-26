package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.property.{ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.browser.{
  CommentNode,
  EventRule,
  HostChecks,
  HostElement,
  HostMutationGuard,
  HtmlText,
  TextAreaContent,
  TextNode,
  UiEvent,
  VoidElements
}
import com.anjunar.scalaee.ui.component.HostNode
import com.anjunar.scalaee.ui.html.HeadSink

import scala.collection.mutable

/** An element of a server render. A backend whose trees live on, as Scala EE Remote's do, builds its elements on this one
  * and notes what changes; everywhere else this class is what is made.
  */
class SsrHostElement(val tagName: String) extends HostElement, SsrNode {
  // The root's host has no name and is never written itself (renderChildrenHtml).
  if (tagName.nonEmpty) HostChecks.tagName(tagName)

  private val attrs      = new FewEntries[String]
  private val styles     = new FewEntries[String]
  private val children   = new mutable.ArrayBuffer[SsrNode](1)
  private val properties = new FewEntries[Any]
  private[ui] var textAreaContent: Option[TextAreaContent] = None

  // The events that the page listens for here, for the islands in it and around it (`islandMark`).
  private var heard = List.empty[String]

  /** Nobody is there whose events a handler could get. The names are kept: an island's element says which of them matter. */
  override def on(eventName: String)(handler: UiEvent => Unit): Subscription = {
    heard ::= eventName
    Subscription.empty
  }

  override def on(eventName: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit): Subscription =
    rule match {
      case rule: EventRule if rule.isSilent => Subscription.empty
      case _                                => on(eventName)(handler)
    }

  def setAttribute(name: String, value: String): Unit = {
    if (attrs.get(name).contains(value)) return
    HostChecks.attributeName(name)
    HostMutationGuard.checkWrite(this)
    attrs(name) = value
  }
  def removeAttribute(name: String): Unit = {
    if (!attrs.contains(name)) return
    HostMutationGuard.checkWrite(this)
    attrs.remove(name)
  }
  def attribute(name: String): Option[String] = attrs.get(name)

  def setProperty(name: String, value: Any): Unit = {
    HostMutationGuard.checkRemoval(this)
    properties(name) = value
    // Only a property with a content attribute reaches the HTML. The rest -- selectedIndex,
    // textContent -- has no attribute form; serializing it would add a bogus attribute the client
    // never set.
    SsrHostElement.reflectedAttributes.get(name).foreach { attribute =>
      value match {
        case boolean: Boolean if boolean => attrs(attribute) = attribute
        case _: Boolean                  => attrs.remove(attribute)
        case null                        => attrs.remove(attribute)
        case other                       => attrs(attribute) = other.toString
      }
    }
  }

  def property[T](name: String): Option[T] =
    properties.get(name).asInstanceOf[Option[T]]

  /** As `style.setProperty`: a name or a value that is not one declaration's is ignored, and what was set stays. */
  def setStyle(name: String, value: String): Unit = {
    HostMutationGuard.checkWrite(this)
    if (HostChecks.isStyleName(name) && HostChecks.isStyleValue(value)) styles(name) = value
  }
  def style(name: String): Option[String] = styles.get(name)
  def removeStyle(name: String): Unit     = {
    HostMutationGuard.checkWrite(this)
    styles.remove(name)
  }

  def setClassNames(names: Seq[String]): Unit =
    if (names.isEmpty) removeAttribute("class")
    else setAttribute("class", names.mkString(" "))

  // Insertion goes through SsrNode, which explains why an insertion marker's position is no longer
  // found by linear search. See CHANGE.md P4-2.
  def insertChild(index: Int, child: HostNode): Unit =
    insertBefore(child, children.lift(index))

  def insertBefore(child: HostNode, before: Option[HostNode]): Unit = {
    require(textAreaContent.isEmpty, "Textarea content does not accept child components.")
    require(
      before.forall {
        case node: SsrNode => node.parentElement.contains(this)
        case _             => false
      },
      "Insertion anchor does not belong to this host."
    )
    if (before.contains(child)) return
    val ssr = child match {
      case node: SsrNode => node
      case _             => throw new IllegalArgumentException("An SSR host requires SSR children.")
    }
    var ancestor: Option[SsrHostElement] = Some(this)
    while (ancestor.nonEmpty) {
      require(!(ancestor.get eq child), "Cannot insert a host into its own subtree.")
      ancestor = ancestor.get.parentElement
    }
    HostMutationGuard.checkInsertion(this, child)
    ssr.parentElement.foreach(_.removeChild(child))
    before match {
      case Some(node) =>
        SsrNode.indexIn(children, node) match {
          case index if index >= 0 =>
            SsrNode.insertInto(children, index, ssr)
            // The marker moved back by exactly one position.
            SsrNode.setHint(node, index + 1)
          case _ =>
            SsrNode.appendTo(children, ssr)
        }

      case None =>
        SsrNode.appendTo(children, ssr)
    }
    ssr.parentElement = Some(this)
  }

  def removeChild(child: HostNode): Unit = {
    val index = SsrNode.indexIn(children, child)
    if (index < 0) return
    HostMutationGuard.checkWrite(this)
    HostMutationGuard.checkRemoval(child)
    children.remove(index)
    // Every later sibling moved back by one. Their hints would now point past them, and a lookup
    // would scan forward in vain before falling back to a full search -- see SsrNode.indexIn.
    // Re-hinting costs no more than the shift the removal itself just performed.
    var shifted = index
    while (shifted < children.length) {
      SsrNode.setHint(children(shifted), shifted)
      shifted += 1
    }
    SsrNode.setHint(child, -1)
    child.asInstanceOf[SsrNode].parentElement = None
  }

  def clearChildren(): Unit = {
    HostMutationGuard.checkRemoval(this)
    children.foreach { child =>
      SsrNode.setHint(child, -1)
      child.parentElement = None
    }
    children.clear()
  }

  def childCount: Int = children.length

  // 1.x's SsrCursor created these; the host its children go into creates them now (UI2, D1).
  private[ui] def newElement(tagName: String): HostElement = new SsrHostElement(tagName)
  private[ui] def newText(text: String): TextNode          = new SsrTextNode(text)
  private[ui] def newComment(text: String): CommentNode    = new SsrCommentNode(text)

  /** 1.x `TextAreaContent.attach` for an SSR host. */
  private[ui] def attachTextAreaContent(initial: String, hydrating: Boolean): TextAreaContent = {
    require(tagName.equalsIgnoreCase("textarea"), "Textarea content requires a textarea host.")
    require(childCount == 0, "Textarea content cannot share a host with child components.")
    HostMutationGuard.checkRemoval(this)
    val content = new SsrHostElement.SsrContent(this, TextAreaContent.normalize(initial))
    textAreaContent = Some(content)
    content
  }

  private[ui] def headSink(html: Option[HostElement]): HeadSink =
    new SsrHeadSink(this, html)

  def renderHtml(): String = {
    // The style string is attribute text like any other: a quoted font-family or an `&` in a
    // url() would otherwise end the attribute early, and the client would read back a different
    // value than the server set.
    val styleStr =
      if (styles.isEmpty) ""
      else s""" style="${escapeAttr(styles.map { case (k, v) => s"$k: $v" }.mkString("; "))}""""

    val attrStr = attrs.map { case (k, v) => s""" $k="${escapeAttr(v)}"""" }.mkString
    val open    = s"<$tagName$attrStr$islandMark$styleStr>"

    if (VoidElements.contains(tagName)) {
      // A void element carries no children: the parser would hoist them out and the client tree
      // would afterwards hydrate against something else. Dropping them silently is the failure mode
      // ARCHITECTURE.md §7 forbids, so this reports instead.
      if (children.nonEmpty) {
        throw new IllegalStateException(
          s"<$tagName> is a void element and cannot have children, " +
            s"but ${children.length} were mounted below it."
        )
      }
      open
    } else if (textAreaContent.nonEmpty) {
      val value = textAreaContent.get.value
      // HTML parsing consumes one leading LF in textarea. An extra LF preserves the actual value.
      val prefix = if (value.startsWith("\n")) "\n" else ""
      s"$open$prefix${HtmlText.escape(value)}</$tagName>"
    } else {
      s"$open${renderChildrenHtml()}</$tagName>"
    }
  }

  /** The program of an island works before its page does, which may sleep after this render (Scala EE Remote) until its user wants
    * something of it. So the island's element says what the page has to do with it, `data-ui-hears`: `*` where the page listens to the
    * island, or to something of its own in it, and otherwise the events that it listens for around it. An island without the mark is its
    * program's alone, and what happens in it wakes nobody.
    */
  private def islandMark: String = {
    val names =
      if (tagName.indexOf('-') <= 0) Nil
      else if (hearsWithin) List("*")
      else Iterator.iterate(parentElement)(_.flatMap(_.parentElement)).takeWhile(_.nonEmpty).flatMap(_.get.heard).toList.distinct.sorted
    if (names.isEmpty) "" else s""" ${SsrHostElement.HearsAttribute}="${escapeAttr(names.mkString(" "))}""""
  }

  private def hearsWithin: Boolean = heard.nonEmpty || children.exists {
    case inner: SsrHostElement => inner.hearsWithin
    case _                     => false
  }

  /** The children as they stand, for a probe that reads the tree back (Tier 1, 18.3), and for a tree that lives on. */
  private[ui] def childNodes: collection.IndexedSeq[SsrNode] = children

  /** The attributes and the inline styles as they stand, in the order they were first set in. */
  private[ui] def attributePairs: Iterator[(String, String)] = attrs.iterator
  private[ui] def stylePairs: Iterator[(String, String)]     = styles.iterator

  /** The children's HTML without this element's own tags. Used for the SSR root: [[SsrRoot]]
    * holds a nameless host so that a component reconciled away at the very top of the tree -- a
    * route outlet's loading placeholder, a root-level `Foreach` item -- is removed from the output
    * the way it would be under a real element. `renderHtml()` there would wrap everything in `<>`.
    *
    * Two adjacent non-empty [[SsrTextNode]] children get [[HtmlText.Boundary]] between them:
    * without it, two sibling text runs with nothing between them parse back as one merged Text
    * node, and hydration would then run out of nodes for the second `text()` call.
    */
  def renderChildrenHtml(): String = {
    val builder         = new mutable.StringBuilder
    var previousWasText = false
    for (child <- children) {
      val isText = child match {
        case text: SsrTextNode => text.getText.nonEmpty
        case _                 => false
      }
      if (isText && previousWasText) builder.append(HtmlText.Boundary)
      builder.append(child.renderHtml())
      previousWasText = isText
    }
    builder.toString()
  }

  private def escapeAttr(value: String): String =
    // Most values need no escaping; the replacements would still build three new strings.
    if (value.indexOf('&') < 0 && value.indexOf('"') < 0 && value.indexOf('<') < 0) value
    else value.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;")
}

object SsrHostElement {

  /** At an island's element: what the page listens for there. Scala EE Remote reads it. */
  private[ui] final val HearsAttribute = "data-ui-hears"

  /** DOM properties that components set during SSR and that have a content attribute to carry them
    * into the HTML, keyed by property name. The attribute name differs in case for `readOnly`; HTML
    * attributes are lowercase.
    */
  private val reflectedAttributes: Map[String, String] =
    Map(
      "value"    -> "value",
      "checked"  -> "checked",
      "selected" -> "selected",
      "disabled" -> "disabled",
      "readOnly" -> "readonly",
      "required" -> "required",
      "multiple" -> "multiple",
      "open"     -> "open",
      "hidden"   -> "hidden"
    )

  /** 1.x `TextAreaContent.SsrContent`: the value lives on the host and is serialized as its text. */
  private final class SsrContent(host: HostElement, initial: String) extends TextAreaContent {
    import TextAreaContent.normalize

    private var current               = initial
    private var baseline              = initial
    private var dirty                 = false
    def value: String                 = current
    def defaultValue: String          = baseline
    def setValue(value: String): Unit = {
      val next = normalize(value)
      if (current != next) {
        HostMutationGuard.checkRemoval(host)
        current = next
        dirty = true
      }
    }
    def setDefaultValue(value: String): Unit = {
      HostMutationGuard.checkRemoval(host)
      baseline = normalize(value)
      if (!dirty) current = baseline
    }
    def reset(): Unit = setValue(defaultValue)
  }
}
