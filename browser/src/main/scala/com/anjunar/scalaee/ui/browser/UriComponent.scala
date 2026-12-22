package com.anjunar.scalaee.ui.browser

/** A part of a URL, a query parameter's value or a segment of a path, as text: JavaScript's `encodeURIComponent` and
  * `decodeURIComponent`, on Node.js and in a browser theirs, and the same on the JVM. A page that builds its addresses
  * with it renders on either server (12.5).
  */
object UriComponent {
  def encode(value: String): String = Engine.encodeUriComponent(value)

  /** The decoded text. Throws where `value` holds a `%` that is no escape, or bytes that are no UTF-8. */
  def decode(value: String): String = Engine.decodeUriComponent(value)
}
