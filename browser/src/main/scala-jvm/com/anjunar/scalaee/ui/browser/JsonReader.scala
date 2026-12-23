package com.anjunar.scalaee.ui.browser

import scala.collection.immutable.ListMap

/** Reads the small JSON a server hands to a render, the request's headers and the bundler's assets, where no JavaScript
  * engine does (12.5). The module depends on no JSON library, and stays so.
  */
private[browser] final class JsonReader(text: String) {
  private var at = 0

  def read(): Any = {
    val result = value(0)
    blanks()
    if (at < text.length) fail("nothing more")
    result
  }

  private def value(depth: Int): Any = {
    if (depth > 200) fail("fewer levels")
    blanks()
    if (at >= text.length) fail("a value")
    text.charAt(at) match {
      case '{' => members(depth)
      case '[' => elements(depth)
      case '"' => string()
      case 't' => word("true", true)
      case 'f' => word("false", false)
      case 'n' => word("null", null)
      case _   => number()
    }
  }

  private def members(depth: Int): Map[String, Any] = {
    val result = ListMap.newBuilder[String, Any]
    at += 1
    if (!next('}')) {
      while ({
        blanks()
        if (at >= text.length || text.charAt(at) != '"') fail("a name")
        val name = string()
        expect(':')
        result += name -> value(depth + 1)
        next(',')
      }) ()
      expect('}')
    }
    result.result()
  }

  private def elements(depth: Int): Vector[Any] = {
    val result = Vector.newBuilder[Any]
    at += 1
    if (!next(']')) {
      while ({ result += value(depth + 1); next(',') }) ()
      expect(']')
    }
    result.result()
  }

  private def string(): String = {
    val out = new java.lang.StringBuilder
    at += 1
    while (at < text.length && text.charAt(at) != '"') {
      val char = text.charAt(at)
      if (char < ' ') fail("an escaped control character")
      at += 1
      if (char != '\\') out.append(char)
      else {
        if (at >= text.length) fail("an escape")
        val escape = text.charAt(at)
        at += 1
        escape match {
          case '"' | '\\' | '/' => out.append(escape)
          case 'b'              => out.append('\b')
          case 'f'              => out.append('\f')
          case 'n'              => out.append('\n')
          case 'r'              => out.append('\r')
          case 't'              => out.append('\t')
          case 'u'              =>
            val digits = text.slice(at, at + 4)
            if (digits.length < 4 || !digits.forall(Character.digit(_, 16) >= 0)) fail("four hexadecimal digits")
            out.append(Integer.parseInt(digits, 16).toChar)
            at += 4
          case _ => fail("an escape")
        }
      }
    }
    if (at >= text.length) fail("the end of a string")
    at += 1
    out.toString
  }

  private def number(): Double = {
    // Where it stands: a copy of the rest for each number would make a long list of numbers slow.
    val number = JsonReader.Number.matcher(text).region(at, text.length)
    if (!number.lookingAt()) fail("a value")
    at = number.end
    number.group.toDouble
  }

  private def word(name: String, value: Any): Any = {
    if (!text.startsWith(name, at)) fail("a value")
    at += name.length
    value
  }

  private def blanks(): Unit =
    while (at < text.length && " \t\n\r".indexOf(text.charAt(at).toInt) >= 0) at += 1

  /** Whether `char` comes next, which is then passed. */
  private def next(char: Char): Boolean = {
    blanks()
    val found = at < text.length && text.charAt(at) == char
    if (found) at += 1
    found
  }

  private def expect(char: Char): Unit = if (!next(char)) fail(s"'$char'")

  private def fail(expected: String): Nothing =
    throw new IllegalArgumentException(s"Not JSON: $expected expected at character $at of: ${text.take(80)}")
}

private[browser] object JsonReader {
  private val Number = "-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?".r.pattern
}
