package com.anjunar.scalaee.ui.remote.testkit

/** The selectors of a style sheet, as far as a test or a listener's rule needs them: a tag's name, `*`, `#id`, `.class`,
  * `[name]`, `[name=value]` with `^=`, `$=`, `*=` and `~=`, `:not(...)` of these, each below another or, with `>`, right
  * below it, and several with commas between them. Any other is refused.
  */
private[testkit] final class Selector private (ways: List[List[Selector.Step]]) {
  import Selector.*

  def matches(element: ScreenElement): Boolean = ways.exists(way => holds(element, way))

  /** The last step first. */
  private def holds(element: ScreenElement, way: List[Step]): Boolean =
    way.head.parts.forall(_.holds(element)) && (way.tail match {
      case Nil  => true
      case rest =>
        if (way.head.isChild) element.parentElement.exists(holds(_, rest))
        else element.ancestors.exists(holds(_, rest))
    })
}

private[testkit] object Selector {

  def apply(text: String): Selector = new Parser(text).selector()

  /** What an element has to be; `isChild` says that the step before is its parent's. */
  final class Step(val parts: List[Part], val isChild: Boolean)

  sealed trait Part {
    def holds(element: ScreenElement): Boolean
  }
  private final class Tag(name: String) extends Part {
    def holds(element: ScreenElement): Boolean = element.tagName.equalsIgnoreCase(name)
  }
  private object Anything extends Part {
    def holds(element: ScreenElement): Boolean = true
  }
  private final class Class(name: String) extends Part {
    def holds(element: ScreenElement): Boolean = element.classNames.contains(name)
  }
  private final class Attribute(name: String, operator: String, value: String) extends Part {
    def holds(element: ScreenElement): Boolean = element.attribute(name).exists(known => operator match {
      case ""   => true
      case "="  => known == value
      case "^=" => value.nonEmpty && known.startsWith(value)
      case "$=" => value.nonEmpty && known.endsWith(value)
      case "*=" => value.nonEmpty && known.contains(value)
      case "~=" => known.split(' ').contains(value)
    })
  }
  private final class Not(parts: List[Part]) extends Part {
    def holds(element: ScreenElement): Boolean = !parts.forall(_.holds(element))
  }

  private final class Parser(text: String) {
    private var at = 0

    private def refuse(): Nothing =
      throw new IllegalArgumentException(s"The test kit does not know the selector '$text': at the character ${at + 1}.")

    private def isAt(char: Char): Boolean = at < text.length && text.charAt(at) == char
    private def skip(): Unit              = while (at < text.length && text.charAt(at).isWhitespace) at += 1
    private def take(char: Char): Unit    = if (isAt(char)) at += 1 else refuse()

    private def name(): String = {
      val from = at
      while (at < text.length && (text.charAt(at).isLetterOrDigit || text.charAt(at) == '-' || text.charAt(at) == '_')) at += 1
      if (from == at) refuse()
      text.substring(from, at)
    }

    def selector(): Selector = {
      var ways = List(way())
      while (isAt(',')) { at += 1; ways ::= way() }
      if (at < text.length) refuse()
      new Selector(ways.reverse)
    }

    private def way(): List[Step] = {
      skip()
      var steps = List(new Step(parts(), false))
      skip()
      while (at < text.length && !isAt(',')) {
        val isChild = isAt('>')
        if (isChild) { at += 1; skip() }
        steps ::= new Step(parts(), isChild)
        skip()
      }
      steps
    }

    private def parts(): List[Part] = {
      var parts = List.empty[Part]
      var part  = this.part()
      while (part != null) { parts ::= part.nn; part = this.part() }
      if (parts.isEmpty) refuse()
      parts
    }

    private def part(): Part | Null =
      if (at == text.length) null
      else text.charAt(at) match {
        case '*'                      => at += 1; Anything
        case '#'                      => at += 1; new Attribute("id", "=", name())
        case '.'                      => at += 1; new Class(name())
        case '['                      => at += 1; attribute()
        case ':'                      =>
          if (!text.startsWith(":not(", at)) refuse()
          at += 5
          val not = new Not(parts())
          take(')')
          not
        case char if char.isLetter    => new Tag(name())
        case _                        => null
      }

    private def attribute(): Part = {
      val attribute = name()
      if (isAt(']')) { at += 1; new Attribute(attribute, "", "") }
      else {
        val operator = if (isAt('=')) "=" else if ("^$*~".indexOf(text.charAt(math.min(at, text.length - 1)).toInt) >= 0) s"${text.charAt(at)}=" else refuse()
        at += operator.length - 1
        take('=')
        val value =
          if (isAt('"') || isAt('\'')) {
            val end = text.indexOf(text.charAt(at).toInt, at + 1)
            if (end < 0) refuse()
            val value = text.substring(at + 1, end)
            at = end + 1
            value
          } else name()
        take(']')
        new Attribute(attribute, operator, value)
      }
    }
  }
}
