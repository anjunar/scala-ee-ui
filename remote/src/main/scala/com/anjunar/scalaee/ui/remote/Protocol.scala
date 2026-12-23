package com.anjunar.scalaee.ui.remote

import java.nio.charset.StandardCharsets

/** What goes over the wire between a page on the server and the browser that shows it (ARCHITECTURE 16.2): JSON arrays
  * in both directions, without names, since the messages are many and short.
  *
  * '''To the browser''', a batch per turn of the page's UI thread: `[number, answered, operation...]`. The batches are
  * numbered from 1 without a gap; `answered` is the number of the last message of the browser's that the page had
  * handled. The server keeps a batch until the browser has shown it, and has no more than [[UnderWay]] on its way: what
  * changes meanwhile goes out as one batch when there is room again. An operation is an array whose first element is one of the codes below.
  *
  * A node travels as `[id, 0, text]` for a text, `[id, 1, label]` for a comment, or
  * `[id, tag, attributes, properties, styles, events, children...]` for an element: a list is flat, a name followed by
  * its value, 0 stands for an empty list, and what is empty at the end is left out. In the list of events the number of a
  * rule may follow the name. A number alone is a node that the browser has already. The server names the nodes; it never
  * gives a number twice in the life of a page.
  *
  * '''To the server''', a message per event: `[number, applied, [field, edits, value...], event, [details...], node, rule,
  * node, rule...]`. The messages are numbered from 1 without a gap; `applied` is the number of the last batch the browser
  * had played when the event happened. The fields come before the event: what the user has changed since the last message,
  * each with the count of the user's edits of that field and its value, a text or for a checkbox and a radio button a
  * boolean. Of a text that was [[LongText]] when the browser last told it, it says what is new only, an [[Edited]] as
  * `[start, end, text]`. A message without an event ends with the fields. The browser keeps a message until it is answered.
  *
  * `[number, applied, [field...], address]` says that the browser has gone to this address, Back or Forward or on a way
  * that was not the page's.
  *
  * `[applied]` alone says that the browser has shown the batches up to this number, and gets no answer. It goes out when
  * [[ConfirmAfter]] has come since the last word, so that a page that changes by itself goes on.
  *
  * `[number, applied, [field...], [[watch, number...], ...]]` tells how the things are now that the page has the browser
  * watch, each with as many numbers as its kind has ([[com.anjunar.scalaee.ui.browser.Watch]]).
  *
  * After the event and what it says of itself comes its way through the page, from the inside to the outside: every node
  * that listens and the rule under which it does, 0 for none. The way is one message, so that the page's handlers run one
  * after the other and one of them can stop the rest, as in a browser. The details are `[key, modifiers]` for a key,
  * `[button, modifiers, x, y]` for a mouse or a pointer, -1 for no button, `[top, left]` for a `scroll`,
  * `[text]` for the `detail` that an island tells with an event of its own, and nothing else; the modifiers are a sum of [[Shift]], [[Ctrl]],
  * [[Alt]] and [[Meta]].
  */
private[ui] object Protocol {

  /** Player and server have to be of one version. */
  final val Version = 5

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

  /** `[7, node, event]`, or `[7, node, event, rule]`: the page listens to this event of the node. */
  final val Listen = 7

  /** `[8, node, event]`, or `[8, node, event, rule]`: it does so no longer. */
  final val Unlisten = 8

  /** `[9, first, last, first, last...]`: the numbers of nodes that are gone, from the first to the last of each pair.
    * After it a batch changes no node any more.
    */
  final val Forget = 9

  /** `[10, rule, flags, pace, ignored, key...]`: what the listeners under the rule of this number want, an `EventRule`.
    * The first operations of a batch that has it; a rule keeps its number as long as the page lives.
    */
  final val Rule = 10

  /** `[11, address, replaces, ways]`: the page has gone to this address, with a new entry in the browser's history, or for
    * 1 with another address for the one shown. `ways` is how many of the user's own ways the page knew, the messages with
    * an address: if there have been more since, the browser stays where the user went. Before what the batch changes.
    */
  final val Navigate = 11

  /** `[12, node, ways]`: scroll to this node, or for 0 to the top. After what the batch changes. */
  final val Scroll = 12

  /** `[13, [attribute, value...], entry...]`: all that the page wants in the head of the document, each entry as
    * `[key, tag, [attribute, value...]]` or with a text at the end; first the attributes of the `<html>` element.
    */
  final val Head = 13

  /** `[14, address]`: the browser loads a file from there, and the page stays. */
  final val Download = 14

  /** `[16, watch, kind, [node...], [number...]]`: the browser looks after something by itself at these nodes and tells of
    * it, a kind of [[com.anjunar.scalaee.ui.browser.Watch]]; `[16, watch]`: it does so no longer. It ends as well when one
    * of the nodes goes, and then the page begins it anew under the same number once they are all there again.
    */
  final val Watching = 16

  /** `[17, node, command]` or `[17, node, command, number]`: the browser does something with the node, one of the commands
    * below. After what the batch changes, in this order.
    */
  final val Command = 17

  /** The commands: [[com.anjunar.scalaee.ui.browser.HostElement]] has them as methods. */
  final val Focus       = 1
  final val SelectText  = 2
  final val ScrollTop   = 3
  final val ScrollLeft  = 4
  final val ScrollTopBy = 5
  final val Reveal      = 6

  /** `[15, address, ways]`: the page is to be left for the one at this address, through the history if it was opened from
    * there. The browser says where it is then. The last operation of a batch.
    */
  final val Back = 15

  /** Whether `text` can be the address of a page: an absolute path of this server with what may follow it, as a browser
    * writes it, in ASCII. `//name` and `/\name` are those of another server.
    */
  private[remote] def isAddress(text: String): Boolean =
    text.length <= LongestAddress && text.startsWith("/") && !text.startsWith("//") && !text.startsWith("/\\") && {
      var index = 0
      while (index < text.length && isPlain(text.charAt(index))) index += 1
      index == text.length
    }

  private def isPlain(char: Char): Boolean = char > ' ' && char < 0x7f

  /** Whether a browser leaves this character of an address as it is, wherever it is in it. */
  private def isKept(char: Char): Boolean = isPlain(char) && char != '"' && char != '<' && char != '>'

  /** An address as a browser writes it, which takes a space or an umlaut for one as well: the page and the browser have to
    * mean the same by one text.
    */
  private[remote] def written(address: String): String =
    if (address == null || address.forall(isKept)) address
    else {
      val out   = new StringBuilder
      var index = 0
      while (index < address.length) {
        val char = address.charAt(index)
        val end  = index + (if (Character.isHighSurrogate(char) && index + 1 < address.length && Character.isLowSurrogate(address.charAt(index + 1))) 2 else 1)
        if (isKept(char)) out.append(char)
        else address.substring(index, end).getBytes(StandardCharsets.UTF_8).foreach { byte =>
          val value = byte & 0xff
          out.append(if (value < 0x10) "%0" else "%").append(value.toHexString.toUpperCase)
        }
        index = end
      }
      out.toString
    }

  private[remote] def requireAddress(text: String): Unit =
    if (text == null || !isAddress(text)) throw new IllegalArgumentException(s"Not an address of a page: '$text'.")

  /** What a server takes in the first line of a request. */
  private final val LongestAddress = 8192

  /** The element that holds the page, which the browser has before the first batch. */
  final val Root = 1

  /** The browser's window, which is a node as far as it can be listened to. */
  final val Window = 2

  /** What a batch or several may weigh that the browser has not confirmed, before the next one waits. */
  final val UnderWay = 64 * 1024

  /** What the browser gets before it confirms by itself. */
  final val ConfirmAfter = 8 * 1024

  /** What a batch weighs: its characters, and something for the keeping of a short one. */
  private[remote] def weight(batch: String): Int = batch.length + 64

  final val Shift = 1
  final val Ctrl  = 2
  final val Alt   = 4
  final val Meta  = 8

  /** From this length on a field's text is one of which only the changes go to the server, once it has all of it. */
  final val LongText = 1024

  /** Whether the user changes this property of a field as well as the page. */
  private[remote] def isInput(property: String): Boolean =
    property == "value" || property == "checked" || property == "selectedIndex"

  /** Whether a user can change what this element holds, a control of a form or an island, which may have a `value`. */
  private[remote] def isField(tagName: String): Boolean =
    tagName == "input" || tagName == "select" || tagName == "textarea" || isIsland(tagName)

  /** Whether a program of its own fills this element: a custom element, whose name has a hyphen. */
  private[remote] def isIsland(tagName: String): Boolean = tagName.indexOf('-') > 0
}

/** What a user made of a text that the server has: its first `start` characters, `text`, and its last `end`. */
private[ui] final class Edited(val start: Int, val end: Int, val text: String) {
  def of(before: String): String = before.substring(0, start) + text + before.substring(before.length - end)
}

private[remote] object Edited {
  def between(before: String, now: String): Edited = {
    val shared = if (before.length < now.length) before.length else now.length
    var start  = 0
    while (start < shared && before.charAt(start) == now.charAt(start)) start += 1
    var end = 0
    while (end < shared - start && before.charAt(before.length - 1 - end) == now.charAt(now.length - 1 - end)) end += 1
    new Edited(start, end, now.substring(start, now.length - end))
  }
}

/** A message that no player sends: it is not JSON, has another form, or names what cannot be. It has changed nothing.
  *
  * @param isTooLarge
  *   whether it is a player's, and what the user has entered is more than the page takes
  */
final class RemoteProtocolException private[remote] (message: String, val isTooLarge: Boolean = false) extends IllegalArgumentException(message)
