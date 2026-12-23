package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.Engine

/** Writes the values of a batch. */
private[remote] object Json {
  private val hex = "0123456789abcdef"

  def value(value: AnyRef | Null, out: java.lang.StringBuilder): Unit = value match {
    case null                       => val _ = out.append("null")
    case text: String               => string(text, out)
    case boolean: java.lang.Boolean => val _ = out.append(if (boolean.booleanValue) "true" else "false")
    case number: java.lang.Double   =>
      // JSON knows neither NaN nor an infinity; JavaScript writes `null` for them as well.
      val _ = out.append(if (number.isNaN || number.isInfinite) "null" else Engine.number(number.doubleValue))
    case other => throw new IllegalArgumentException(s"No JSON for ${other.getClass.getName}")
  }

  def string(text: String, out: java.lang.StringBuilder): Unit = {
    out.append('"')
    var index = 0
    while (index < text.length) {
      text.charAt(index) match {
        case '"'                                       => out.append("\\\"")
        case '\\'                                      => out.append("\\\\")
        case '\n'                                      => out.append("\\n")
        case '\r'                                      => out.append("\\r")
        case '\t'                                      => out.append("\\t")
        case c if c < ' ' || isLoneSurrogate(text, index) =>
          out.append("\\u").append(hex.charAt(c >> 12 & 15)).append(hex.charAt(c >> 8 & 15))
          out.append(hex.charAt(c >> 4 & 15)).append(hex.charAt(c & 15))
        case c                                         => out.append(c)
      }
      index += 1
    }
    val _ = out.append('"')
  }

  /** Half a character cannot be written as UTF-8 and would arrive as another one: a text that was cut in the middle of a
    * pair.
    */
  private def isLoneSurrogate(text: String, index: Int): Boolean = {
    val c = text.charAt(index)
    if (Character.isHighSurrogate(c)) index + 1 == text.length || !Character.isLowSurrogate(text.charAt(index + 1))
    else Character.isLowSurrogate(c) && (index == 0 || !Character.isHighSurrogate(text.charAt(index - 1)))
  }
}
