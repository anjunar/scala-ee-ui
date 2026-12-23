package com.anjunar.scalaee.ui.remote.testkit

import com.anjunar.scalaee.property.{ReadOnlyProperty, Subscription}
import com.anjunar.scalaee.ui.browser.*
import com.anjunar.scalaee.ui.component.HostNode
import com.anjunar.scalaee.ui.html.HeadSink

import scala.collection.mutable

/** What a [[Screen]] shows: an element, a text, or a comment. */
sealed trait ScreenNode extends HtmlNode {
  private[testkit] var parent: ScreenElement | Null = null

  /** The element that this is in. */
  def parentElement: Option[ScreenElement] = Option(parent)

  final def underlying: Any    = this
  final def isBrowser: Boolean = true

  private[ui] def containsNode(inner: HtmlNode): Boolean = inner eq this

  /** Adds what a user reads here to `out`: what is not shown is left out, and a block begins with a space. */
  private[testkit] def read(out: java.lang.StringBuilder): Unit
}

final class ScreenText private[testkit] (private var value: String) extends TextNode with ScreenNode {
  def setText(next: String): Unit = value = next
  def getText: String             = value
  def renderHtml(): String        = HtmlText.escape(value)

  private[testkit] def read(out: java.lang.StringBuilder): Unit = { val _ = out.append(value) }
}

final class ScreenComment private[testkit] (val text: String) extends CommentNode with ScreenNode {
  def renderHtml(): String                                      = s"<!--$text-->"
  private[testkit] def read(out: java.lang.StringBuilder): Unit = ()
}

/** An element that a [[Screen]] shows. A test looks at it, looks for others in it, and does with it what a user does.
  *
  * What a user cannot do fails with a [[ScreenException]] that says why: click a button that is disabled or not shown, or
  * use what the page has taken away. What the user does has reached the page when the call returns, and the page's answer
  * is shown.
  */
final class ScreenElement private[testkit] (val tagName: String, screen: Screen) extends HostElement with ScreenNode {
  import ScreenElement.*

  private val attributes = mutable.LinkedHashMap.empty[String, String]
  private val properties = mutable.HashMap.empty[String, Any]
  private val styles     = mutable.LinkedHashMap.empty[String, String]
  private val children   = mutable.ArrayBuffer.empty[ScreenNode]
  private val listeners  = mutable.ArrayBuffer.empty[Listener]
  private var content: TextAreaContent | Null = null
  private var top                             = 0.0
  private var left                            = 0.0

  override def toString: String = {
    val named = Seq("id", "name", "type", "class").flatMap(name => attribute(name).map(value => s""" $name="$value""""))
    s"<$tagName${named.mkString}>"
  }

  // --- to look at -------------------------------------------------------------------------------------------------------

  /** What a user reads in it: without what is hidden, and with one space where the browser would have some or a new line. */
  def text: String = {
    screen.look()
    val out = new java.lang.StringBuilder
    read(out)
    out.toString.split("[\\s\u00a0]+").filter(_.nonEmpty).mkString(" ")
  }

  /** What the field holds: its text, or the value of the option that is chosen. */
  def value: String = {
    screen.look()
    property[Any]("value").fold("")(_.toString)
  }

  def isChecked: Boolean = { screen.look(); isOn("checked") }

  /** Whether it, or a field set around it, is disabled. */
  def isDisabled: Boolean = {
    screen.look()
    isOn("disabled") || ancestors.exists(element => element.tagName == "fieldset" && element.isOn("disabled"))
  }

  /** Whether the page shows it: it is there, and neither it nor what it is in says that it is hidden. A style sheet's say
    * is not known here.
    */
  def isShown: Boolean = { screen.look(); isThere && !isHidden && !ancestors.exists(_.isHidden) }

  /** Whether the user is in it. */
  def isFocused: Boolean = { screen.look(); screen.focused eq this }

  def classNames: Seq[String] = attribute("class").toSeq.flatMap(_.split(' ')).filter(_.nonEmpty)

  /** The page's HTML from here, for a message. */
  def html: String = { screen.look(); renderHtml() }

  /** How far it is scrolled. */
  def scrollTop: Double  = { screen.look(); top }
  def scrollLeft: Double = { screen.look(); left }

  // --- to look for ------------------------------------------------------------------------------------------------------

  def childNodes: Seq[ScreenNode]      = { screen.look(); children.toSeq }
  def elements: Seq[ScreenElement]     = childNodes.collect { case element: ScreenElement => element }

  /** From the inside to the outside, without this element. */
  def ancestors: Seq[ScreenElement] = {
    val found = mutable.ArrayBuffer.empty[ScreenElement]
    var at    = parent
    while (at != null) { found += at.nn; at = at.nn.parent }
    found.toSeq
  }

  /** Every element in it that this selector of a style sheet's is for, in the order of the document. */
  def all(selector: String): Seq[ScreenElement] = {
    screen.look()
    val wanted = Selector(selector)
    val found  = mutable.ArrayBuffer.empty[ScreenElement]
    def in(element: ScreenElement): Unit = element.children.foreach {
      case child: ScreenElement =>
        if (wanted.matches(child)) found += child
        in(child)
      case _ => ()
    }
    in(this)
    found.toSeq
  }

  def exists(selector: String): Boolean = all(selector).nonEmpty

  /** The element in it that this selector is for. There has to be one, and only one. */
  def one(selector: String): ScreenElement = only(all(selector), s"'$selector'")

  /** The only one of these that reads `text`. */
  def one(selector: String, text: String): ScreenElement = only(all(selector).filter(_.text == text), s"'$selector' that reads '$text'")

  /** The button of this name: what it reads, or what it is called for those who do not see it. */
  def button(name: String): ScreenElement = only(shown(Buttons).filter(_.isCalled(name)), s"button '$name'")

  /** The link of this name. */
  def link(name: String): ScreenElement = only(shown("a[href]").filter(_.isCalled(name)), s"link '$name'")

  /** The field with this label. One without a label may be called by its placeholder or its `name`. An island is a field as
    * well: its program does not run here, and what is entered is what that would say.
    */
  def field(label: String): ScreenElement = {
    val fields  = all("*").filter(element => (isIsland(element) || IsField.matches(element)) && element.isShown)
    val root    = screen.root
    val labels  = root.all("label").filter(one => trimmed(one.text) == label)
    val labeled = fields.filter { field =>
      labels.exists(one => one.attribute("for").exists(id => id.nonEmpty && field.attribute("id").contains(id)) || field.ancestors.contains(one)) ||
      field.isCalled(label)
    }
    if (labeled.nonEmpty) only(labeled, s"field '$label'")
    else {
      val placed = fields.filter(_.attribute("placeholder").contains(label))
      only(if (placed.nonEmpty) placed else fields.filter(_.attribute("name").contains(label)), s"field '$label'")
    }
  }

  private def shown(selector: String): Seq[ScreenElement] = all(selector).filter(_.isShown)

  private def isCalled(name: String): Boolean =
    attribute("aria-label").orElse(if (isIsland(this)) property[Any]("label").map(_.toString) else None) match {
      case Some(label) => label == name
      case None        =>
        val by = attribute("aria-labelledby").toSeq.flatMap(_.split(' ')).filter(_.nonEmpty)
        if (by.nonEmpty) by.flatMap(id => screen.root.all(s"""[id="$id"]""")).map(_.text).mkString(" ") == name
        else if (tagName == "input") Screen.IsPressed(kind) && (value == name || attribute("alt").contains(name))
        else !isField && (text == name || text.isEmpty && attribute("title").contains(name))
    }

  private def only(found: Seq[ScreenElement], what: String): ScreenElement =
    if (found.size == 1) found.head
    else throw new ScreenException(
      if (found.isEmpty) s"There is no $what in $this, which reads: ${text.take(2000)}"
      else s"There are ${found.size} elements for $what in $this: ${found.take(10).mkString(", ")}"
    )

  // --- to use -----------------------------------------------------------------------------------------------------------

  /** Clicks, with what a click has before and after it: the focus, a check box that changes, a form that is sent, a link
    * that is followed.
    */
  def click(modifiers: Modifier*): Unit       = screen.click(this, modifiers)
  def doubleClick(modifiers: Modifier*): Unit = screen.doubleClick(this, modifiers)

  /** Types this text in place of what is in the field. */
  def enter(text: String): Unit = screen.enter(this, text)

  /** Presses a key, `"a"`, `"Enter"`, `"ArrowDown"`: with the focus here. It types nothing; Enter sends a form. */
  def press(key: String, modifiers: Modifier*): Unit = screen.press(this, key, modifiers)

  /** Checks a check box or a radio button, or takes the check away, if it is not so already. */
  def check(isChecked: Boolean = true): Unit = if (this.isChecked != isChecked) click()

  /** Chooses the option of a `<select>` that reads like this, or has this value. */
  def choose(option: String): Unit = screen.choose(this, option)

  /** Goes there, and leaves where the user was. */
  def focusHere(): Unit = screen.goTo(this)

  /** Leaves it, for nowhere. */
  def leave(): Unit = screen.leave(this)

  def scrollTo(top: Double): Unit = screen.scroll(this, top, left)

  /** An event that nothing here makes, a drag or one of an island's own; `detail` is what the latter says. */
  def fire(event: String, detail: String = ""): Unit = screen.fire(this, event, detail)

  /** From now on the browser shows it as large as this, in pixels. */
  def showAs(width: Double, height: Double): Unit = screen.resize(this, width, height)

  /** It comes in sight of the user or goes out of it, for a page that asks for that. There is no layout here that could
    * say it by itself.
    */
  def comeInSight(isInSight: Boolean = true): Unit = screen.see(this, isInSight)

  // --- for the screen ---------------------------------------------------------------------------------------------------

  private[testkit] def isThere: Boolean = (this eq screen.root) || ancestors.lastOption.exists(_ eq screen.root)
  private[testkit] def isField: Boolean = tagName == "input" || tagName == "select" || tagName == "textarea" || isIsland(this)
  private[testkit] def kind: String     = if (tagName == "input") attribute("type").getOrElse("text").toLowerCase else ""

  private[testkit] def isOn(name: String): Boolean = properties.get(name) match {
    case Some(value) => value == true
    case None        => attributes.contains(name.toLowerCase)
  }

  private def isHidden: Boolean =
    attributes.contains("hidden") || styles.get("display").contains("none") || styles.get("visibility").contains("hidden") ||
      attributes.get("style").exists(_.replace(" ", "").contains("display:none")) || kind == "hidden" || NeverShown(tagName)

  private[testkit] def options: Seq[ScreenElement] = all("option")

  private[testkit] def valueOfOption: String = property[Any]("value").fold(text)(_.toString)

  /** This one's handlers for `event`, as they are now. */
  private[testkit] def handlers(event: String, isWindow: Boolean): Seq[UiEvent => Unit] =
    listeners.toSeq.filter(listener => listener.event == event && listener.isWindow == isWindow).map(_.handler)

  private[testkit] def scrolled(top: Double, left: Double): Unit = {
    this.top = top
    this.left = left
  }

  private[testkit] def reset(): Unit = {
    if (content != null) content.nn.reset()
    else if (Screen.IsCheckable(kind)) properties("checked") = attributes.contains("checked")
    else if (tagName == "input") properties("value") = attributes.getOrElse("value", "")
    else if (tagName == "select") properties.remove("value")
  }

  private[testkit] def read(out: java.lang.StringBuilder): Unit =
    if (tagName == "br") { val _ = out.append(' ') }
    else if (!isHidden && !isField) {
      val isBlock = !Inline(tagName)
      if (isBlock) out.append(' ')
      children.foreach(_.read(out))
      if (isBlock) { val _ = out.append(' ') }
    }

  // --- what the player writes -------------------------------------------------------------------------------------------

  def setAttribute(name: String, value: String): Unit = attributes(name) = value
  def removeAttribute(name: String): Unit             = { val _ = attributes.remove(name) }
  def attribute(name: String): Option[String]         = attributes.get(name)
  def setClassNames(names: Seq[String]): Unit         = attributes("class") = names.mkString(" ")

  def setProperty(name: String, value: Any): Unit = {
    properties(name) = value
    Reflected.get(name).foreach(attribute => if (value == true) attributes(attribute) = "" else attributes.remove(attribute))
  }

  /** What a browser's element answers, also where nobody has set it. */
  def property[T](name: String): Option[T] = {
    val found: Option[Any] = name match {
      case "value" if content != null       => Some(content.nn.value)
      case "form"                           => ancestors.find(_.tagName == "form")
      case "checked" if tagName == "input"  => Some(isOn("checked"))
      case "value" if !properties.contains("value") =>
        if (tagName == "select") {
          val options = this.options
          options.find(_.isOn("selected")).orElse(options.headOption).map(_.valueOfOption).orElse(Some(""))
        } else attributes.get("value").orElse(if (Screen.IsCheckable(kind)) Some("on") else if (tagName == "input") Some("") else None)
      case _ => properties.get(name)
    }
    found.map(_.asInstanceOf[T])
  }

  def setStyle(name: String, value: String): Unit = styles(name) = value
  def removeStyle(name: String): Unit             = { val _ = styles.remove(name) }
  def style(name: String): Option[String]         = styles.get(name)

  def childCount: Int                                = children.size
  def insertChild(index: Int, child: HostNode): Unit = insertBefore(child, children.lift(index))

  def insertBefore(child: HostNode, before: Option[HostNode]): Unit = if (!before.contains(child)) {
    val node = child.asInstanceOf[ScreenNode]
    node.parentElement.foreach(_.removeChild(node))
    val index = before.fold(children.size)(next => children.indexWhere(_ eq next))
    require(index >= 0, s"$this does not have the child before which another is to go.")
    children.insert(index, node)
    node.parent = this
  }

  def removeChild(child: HostNode): Unit = {
    val index = children.indexWhere(_ eq child)
    if (index >= 0) children.remove(index).parent = null
  }

  def clearChildren(): Unit = {
    children.foreach(_.parent = null)
    children.clear()
  }

  override def on(event: String)(handler: UiEvent => Unit): Subscription = listen(new Listener(event, handler, false))

  override def onWindow(event: String, rule: EventRule | ReadOnlyProperty[EventRule])(handler: UiEvent => Unit): Subscription =
    listen(new Listener(event, event => EventRule.now(rule).at(this)(event)(handler), true))

  private def listen(listener: Listener): Subscription = {
    listeners += listener
    Subscription.onClose { val _ = listeners -= listener }
  }

  override def focus(): Unit                                    = screen.moveFocus(this)
  override def selectText(): Unit                               = screen.moveFocus(this)
  override private[ui] def scrollTopTo(top: Double): Unit       = this.top = top
  override private[ui] def scrollLeftTo(left: Double): Unit     = this.left = left
  override private[ui] def scrollTopBy(distance: Double): Unit  = top += distance

  def renderHtml(): String = {
    def escaped(value: String) = HtmlText.escape(value).replace("\"", "&quot;")
    val style = if (styles.isEmpty) "" else s""" style="${escaped(styles.map((name, value) => s"$name: $value").mkString("; "))}""""
    val open  = s"<$tagName${attributes.map((name, value) => s""" $name="${escaped(value)}"""").mkString}$style>"
    if (VoidElements.contains(tagName)) open
    else s"$open${if (content == null) children.map(_.renderHtml()).mkString else HtmlText.escape(content.nn.value)}</$tagName>"
  }

  override private[ui] def containsNode(inner: HtmlNode): Boolean = (inner eq this) || children.exists(_.containsNode(inner))

  private[ui] def newElement(tagName: String): HostElement = new ScreenElement(tagName, screen)
  private[ui] def newText(text: String): TextNode          = new ScreenText(text)
  private[ui] def newComment(text: String): CommentNode    = new ScreenComment(text)

  private[ui] def attachTextAreaContent(initial: String, hydrating: Boolean): TextAreaContent = {
    val made = new TextAreaContent {
      private var now              = TextAreaContent.normalize(initial)
      private var first            = now
      private var isTouched        = false
      def value: String            = now
      def defaultValue: String     = first
      def setValue(value: String): Unit = { now = TextAreaContent.normalize(value); isTouched = true }
      def setDefaultValue(value: String): Unit = {
        first = TextAreaContent.normalize(value)
        if (!isTouched) now = first
      }
      def reset(): Unit = { now = first; isTouched = false }
    }
    content = made
    made
  }

  private[testkit] def textArea: TextAreaContent | Null = content

  private[ui] def headSink(html: Option[HostElement]): HeadSink = throw new UnsupportedOperationException("The head of the document is the frame's.")
}

private object ScreenElement {
  private final class Listener(val event: String, val handler: UiEvent => Unit, val isWindow: Boolean)

  private final val Buttons = "button, input[type=submit], input[type=button], input[type=reset], input[type=image], [role=button], [role=tab], [role=menuitem], summary"
  private val IsField = Selector("input, select, textarea, [role=textbox], [role=combobox], [role=checkbox], [role=switch], [contenteditable]")

  private def isIsland(element: ScreenElement): Boolean = element.tagName.indexOf('-') > 0

  /** The properties that an attribute shows. */
  private val Reflected = Map(
    "disabled" -> "disabled", "readOnly" -> "readonly", "required" -> "required", "multiple" -> "multiple", "open" -> "open",
    "hidden" -> "hidden", "selected" -> "selected"
  )

  private val NeverShown = Set("script", "style", "template", "head", "datalist")

  /** Between these there is no space unless the page has one. */
  private val Inline = Set("a", "abbr", "b", "bdi", "bdo", "cite", "code", "data", "dfn", "em", "i", "kbd", "mark", "q", "s", "samp",
    "small", "span", "strong", "sub", "sup", "time", "u", "var", "wbr")

  /** A label without what says that the field is required. */
  private def trimmed(label: String): String = label.stripSuffix("*").trim.stripSuffix(":").trim
}
