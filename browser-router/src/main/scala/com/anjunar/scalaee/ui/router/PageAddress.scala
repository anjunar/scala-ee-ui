package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.browser.UriComponent

/** The address of a page of the application, made by calling the page: `Pages(_.post(slug))`, see [[PageContract]].
  *
  * It is the application's address, without base path and language, which a link, `navigate` and `hrefFor` add. Whoever
  * has one has a page that exists, with every value its address needs.
  *
  * @param path
  *   the path, encoded, `/posts/a%20b`
  * @param query
  *   the query's parameters in their order, not encoded
  * @param fragment
  *   the place on the page, not encoded
  */
final class PageAddress private (
    val path: String,
    val query: Seq[(String, String)],
    val fragment: Option[String]
) {

  /** The same page at the element with the id `name`. */
  def withFragment(name: String): PageAddress =
    new PageAddress(path, query, Some(name))

  /** Path, query and fragment, encoded. */
  def url: String =
    path + suffix

  /** What follows the path in [[url]]. */
  private[router] def suffix: String = {
    val search =
      if (query.isEmpty) ""
      else
        query
          .map((name, value) => s"${UriComponent.encode(name)}=${UriComponent.encode(value)}")
          .mkString("?", "&", "")
    search + fragment.map(name => s"#${UriComponent.encode(name)}").getOrElse("")
  }

  override def equals(other: Any): Boolean =
    other match {
      case that: PageAddress => path == that.path && query == that.query && fragment == that.fragment
      case _                 => false
    }

  override def hashCode(): Int =
    (path, query, fragment).hashCode

  override def toString: String =
    url
}

/** What the code that [[PageContract.apply]] writes calls. */
object PageAddress {

  def of(path: String*)(query: Seq[(String, String)]*): PageAddress = {
    val joined = path.mkString
    new PageAddress(if (joined.length > 1) joined.stripSuffix("/") else joined, query.flatten, None)
  }

  /** The segment of the path that `value` is. */
  def segment[T](page: String, name: String, value: T, by: PathValue[T]): String =
    encoded(page, name, by.write(value))

  /** The rest of the path, several segments. */
  def rest(page: String, name: String, value: String): String =
    if (value.isEmpty) ""
    else value.split("/", -1).iterator.map(encoded(page, name, _)).mkString("/")

  // A browser takes "." and ".." out of a path, encoded too, and an empty segment is no segment for the router: such a
  // link would lead to another page.
  private def encoded(page: String, name: String, text: String): String = {
    require(
      text.nonEmpty && text != "." && text != "..",
      s"The page '$page' has no address for $name = \"$text\": a segment of a path cannot be empty, \".\" or \"..\"."
    )
    UriComponent.encode(text)
  }
}
