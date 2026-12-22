package com.anjunar.scalaee.ui.browser

/** What the DOM refuses, refused on the server too: the string backend writes names and style values into markup, where
  * the browser's `createElement`, `setAttribute` and `style.setProperty` would not have taken them (the security
  * review's UI-2), and Remote's mirror would send them to a browser that throws.
  */
private[ui] object HostChecks {

  /** Characters that end a name in markup: the DOM throws an `InvalidCharacterError` for such a name. */
  private def endsName(c: Char): Boolean =
    c <= ' ' || c == 0x7f || c == '"' || c == '\'' || c == '<' || c == '>' || c == '/' || c == '='

  private def allPlain(name: String): Boolean = {
    var i = 0
    while (i < name.length && !endsName(name.charAt(i))) i += 1
    i == name.length
  }

  /** An element's name starts with a letter, as the parser needs it. */
  def tagName(name: String): Unit =
    if (name.isEmpty || !isLetter(name.charAt(0)) || !allPlain(name))
      throw new IllegalArgumentException(s"not an element's name: '${shown(name)}'")

  def attributeName(name: String): Unit =
    if (name.isEmpty || !allPlain(name))
      throw new IllegalArgumentException(s"not an attribute's name: '${shown(name)}'")

  private def isLetter(c: Char): Boolean = c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'

  private def shown(name: String): String =
    name.take(60).map(c => if (c < ' ' || c == 0x7f) '?' else c)

  /** Whether `style.setProperty` would know `name` as a property's name. It ignores any other, and so does the server. */
  def isStyleName(name: String): Boolean =
    name.nonEmpty && name.forall(c => isLetter(c) || c >= '0' && c <= '9' || c == '-' || c == '_' || c >= 0x80)

  /** Whether `value` is one declaration's value: no `;` or `}` outside strings, comments and brackets, and nothing left
    * open at its end, which would swallow the declarations after it. `style.setProperty` ignores a value with a `;`,
    * and so does the server; `url(data:image/png;base64,…)` is one value.
    */
  def isStyleValue(value: String): Boolean = {
    var i = 0
    while (i < value.length && !isSpecial(value.charAt(i))) i += 1
    i == value.length || isOneValue(value, i)
  }

  private def isSpecial(c: Char): Boolean = c match {
    case ';' | '"' | '\'' | '\\' | '/' | '(' | ')' | '[' | ']' | '{' | '}' => true
    case _                                                                 => false
  }

  private def isOneValue(value: String, from: Int): Boolean = {
    val length = value.length
    val open   = new StringBuilder // the closing brackets still to come, the innermost last
    var i      = from
    var good   = true

    /** The index after a string or an unquoted `url(`, or -1 where it does not end. */
    def skipTo(end: Char, start: Int): Int = {
      var j = start
      while (j < length && value.charAt(j) != end) {
        val c = value.charAt(j)
        if (c == '\n' || c == '\r' || c == '\f') return -1
        j += (if (c == '\\') 2 else 1)
      }
      if (j < length) j + 1 else -1
    }

    def isUrl(bracket: Int): Boolean =
      bracket >= 3 && value.regionMatches(true, bracket - 3, "url", 0, 3) &&
        (bracket == 3 || !isStyleName(value.substring(bracket - 4, bracket - 3)))

    while (good && i < length) {
      value.charAt(i) match {
        case ';' if open.isEmpty                                  => good = false
        case quote @ ('"' | '\'')                                 =>
          i = skipTo(quote, i + 1)
          good = i >= 0
        case '\\'                                                 =>
          good = i + 1 < length
          i += 2
        case '/' if i + 1 < length && value.charAt(i + 1) == '*'  =>
          val end = value.indexOf("*/", i + 2)
          good = end >= 0
          i = end + 2
        case '('                                                  =>
          var first = i + 1
          while (first < length && value.charAt(first) <= ' ') first += 1
          if (isUrl(i) && first < length && value.charAt(first) != '"' && value.charAt(first) != '\'') {
            i = skipTo(')', i + 1)
            good = i >= 0
          } else {
            open.append(')')
            i += 1
          }
        case '['                                                  =>
          open.append(']')
          i += 1
        case '{'                                                  =>
          open.append('}')
          i += 1
        case close @ (')' | ']' | '}')                            =>
          good = open.nonEmpty && open.last == close
          if (good) open.setLength(open.length - 1)
          i += 1
        case _                                                    => i += 1
      }
    }
    good && open.isEmpty
  }
}
