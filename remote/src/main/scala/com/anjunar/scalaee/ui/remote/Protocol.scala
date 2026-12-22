package com.anjunar.scalaee.ui.remote

/** What goes over the wire between a page on the server and the browser that shows it (ARCHITECTURE 16.2): JSON arrays
  * in both directions, without names, since the messages are many and short.
  *
  * '''To the browser''', a batch per turn of the page's UI thread: `[number, answered, operation...]`. The batches are
  * numbered from 1 without a gap; `answered` is the number of the last message of the browser's that the page had
  * handled. An operation is an array whose first element is one of the codes below.
  *
  * A node travels as `[id, 0, text]` for a text, `[id, 1, label]` for a comment, or
  * `[id, tag, attributes, properties, styles, events, children...]` for an element: a list is flat, a name followed by
  * its value, 0 stands for an empty list, and what is empty at the end is left out. A number alone is a node that the
  * browser has already. The server names the nodes; it never gives a number twice in the life of a page.
  *
  * '''To the server''', a message per event: `[number, applied, [field, edits, value...], node, event, details...]`. The
  * messages are numbered from 1 without a gap; `applied` is the number of the last batch the browser had played when the
  * event happened. The fields come before the event: what the user has changed since the last message, each with the
  * count of the user's edits of that field and its value, a text or for a checkbox a boolean. A message without an event
  * ends with the fields.
  */
private[ui] object Protocol {

  /** Player and server have to be of one version. */
  final val Version = 1

  /** `[0, parent, before, node...]`: nodes that go into `parent`, in this order, before its child `before`, or at the end
    * for 0.
    */
  final val Insert = 0

  /** `[1, parent, before, node]`: a node of the browser's goes there. */
  final val Move = 1

  /** `[2, parent, node...]`: these children of `parent` go, and everything below them. */
  final val Remove = 2

  /** `[3, node, text]`. */
  final val Text = 3

  /** `[4, node, name, value]`, `null` to remove the attribute. */
  final val Attribute = 4

  /** `[5, node, name, value]`; for what a user can change ([[isInput]]) with the count of the user's edits that the
    * server knew: `[5, node, "value", value, edits]`. A field that the user has changed since keeps what it holds.
    */
  final val Property = 5

  /** `[6, node, name, value]`, `null` to remove the style. */
  final val Style = 6

  /** `[7, node, event]`: the page listens to this event of the node. */
  final val Listen = 7

  /** `[8, node, event]`: it does so no longer. */
  final val Unlisten = 8

  /** `[9, first, last, first, last...]`: the numbers of nodes that are gone, from the first to the last of each pair. The
    * last operation of a batch that has it.
    */
  final val Forget = 9

  /** The element that holds the page, which the browser has before the first batch. */
  final val Root = 1

  /** Whether the user changes this property of a field as well as the page. */
  private[remote] def isInput(property: String): Boolean =
    property == "value" || property == "checked" || property == "selectedIndex"
}

/** A message that no player sends: it is not JSON, has another form, or names what cannot be. It has changed nothing. */
final class RemoteProtocolException private[remote] (message: String) extends IllegalArgumentException(message)
