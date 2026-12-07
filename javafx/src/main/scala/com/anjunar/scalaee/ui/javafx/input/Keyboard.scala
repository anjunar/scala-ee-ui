package com.anjunar.scalaee.ui.javafx.input

import java.util.Locale
import javafx.scene.input.{KeyCode, KeyCodeCombination, KeyCombination, KeyEvent}

/** Immutable snapshot of keyboard modifier keys (§4). */
final case class KeyModifiers(
    ctrl: Boolean = false,
    alt: Boolean = false,
    shift: Boolean = false,
    meta: Boolean = false
) {

  def isEmpty: Boolean = !ctrl && !alt && !shift && !meta

  def count: Int =
    (if (ctrl) 1 else 0) +
      (if (alt) 1 else 0) +
      (if (shift) 1 else 0) +
      (if (meta) 1 else 0)

  def format: String = {
    val parts = Vector.newBuilder[String]
    if (ctrl) parts += "Ctrl"
    if (alt) parts += "Alt"
    if (shift) parts += "Shift"
    if (meta) parts += "Meta"
    parts.result().mkString("+")
  }
}

object KeyModifiers {
  val None: KeyModifiers  = KeyModifiers()
  val Ctrl: KeyModifiers  = KeyModifiers(ctrl = true)
  val Alt: KeyModifiers   = KeyModifiers(alt = true)
  val Shift: KeyModifiers = KeyModifiers(shift = true)
  val Meta: KeyModifiers  = KeyModifiers(meta = true)

  def fromEvent(event: KeyEvent): KeyModifiers =
    KeyModifiers(
      ctrl = event.isControlDown,
      alt = event.isAltDown,
      shift = event.isShiftDown,
      meta = event.isMetaDown
    )
}

/** Canonical keyboard shortcut consisting of a non-modifier [[KeyCode]] and [[KeyModifiers]].
  *
  * Supports round-trip parsing/formatting (`"Ctrl+Shift+F"`, `"Alt+Enter"`, `"Ctrl+\\"`, `"F5"`)
  * and conversion to JavaFX [[KeyCodeCombination]] for menu accelerators.
  */
final case class KeyChord(
    code: KeyCode,
    modifiers: KeyModifiers = KeyModifiers.None
) {
  require(!KeyChord.isPureModifier(code) && code != KeyCode.UNDEFINED, s"Invalid chord key: $code")

  def format: String = {
    val keyPart = KeyChord.formatCode(code)
    if (modifiers.isEmpty) keyPart else s"${modifiers.format}+$keyPart"
  }

  def displayText: String = format

  def matches(event: KeyEvent): Boolean =
    KeyChord.fromEvent(event).contains(this)

  def toKeyCombination: Option[KeyCodeCombination] =
    try {
      def mod(active: Boolean): KeyCombination.ModifierValue =
        if (active) KeyCombination.ModifierValue.DOWN else KeyCombination.ModifierValue.UP

      Some(
        new KeyCodeCombination(
          code,
          mod(modifiers.shift),
          mod(modifiers.ctrl),
          mod(modifiers.alt),
          mod(modifiers.meta),
          KeyCombination.ModifierValue.UP
        )
      )
    } catch {
      case _: IllegalArgumentException => None
    }

  override def toString: String = format
}

object KeyChord {

  def isPureModifier(code: KeyCode): Boolean = code match {
    case KeyCode.SHIFT | KeyCode.CONTROL | KeyCode.ALT | KeyCode.ALT_GRAPH | KeyCode.META |
        KeyCode.WINDOWS | KeyCode.COMMAND =>
      true
    case _ => false
  }

  private val canonicalNames: Map[KeyCode, String] = Map(
    KeyCode.ENTER       -> "Enter",
    KeyCode.ESCAPE      -> "Escape",
    KeyCode.BACK_SPACE  -> "Backspace",
    KeyCode.TAB         -> "Tab",
    KeyCode.SPACE       -> "Space",
    KeyCode.DELETE      -> "Delete",
    KeyCode.INSERT      -> "Insert",
    KeyCode.HOME        -> "Home",
    KeyCode.END         -> "End",
    KeyCode.PAGE_UP     -> "PageUp",
    KeyCode.PAGE_DOWN   -> "PageDown",
    KeyCode.UP          -> "Up",
    KeyCode.DOWN        -> "Down",
    KeyCode.LEFT        -> "Left",
    KeyCode.RIGHT       -> "Right",
    KeyCode.BACK_SLASH  -> "\\",
    KeyCode.SLASH       -> "/",
    KeyCode.PERIOD      -> ".",
    KeyCode.COMMA       -> ",",
    KeyCode.SEMICOLON   -> ";",
    KeyCode.EQUALS      -> "=",
    KeyCode.PLUS        -> "+",
    KeyCode.MINUS       -> "-",
    KeyCode.MULTIPLY    -> "*",
    KeyCode.ASTERISK    -> "*",
    KeyCode.BACK_QUOTE  -> "`",
    KeyCode.OPEN_BRACKET  -> "[",
    KeyCode.CLOSE_BRACKET -> "]"
  ) ++ (0 to 9).map(d => KeyCode.valueOf(s"DIGIT$d") -> d.toString)

  private val parseAliases: Map[String, KeyCode] = {
    val base = Map(
      "enter"        -> KeyCode.ENTER,
      "return"       -> KeyCode.ENTER,
      "esc"          -> KeyCode.ESCAPE,
      "escape"       -> KeyCode.ESCAPE,
      "backspace"    -> KeyCode.BACK_SPACE,
      "back_space"   -> KeyCode.BACK_SPACE,
      "bs"           -> KeyCode.BACK_SPACE,
      "tab"          -> KeyCode.TAB,
      "space"        -> KeyCode.SPACE,
      "del"          -> KeyCode.DELETE,
      "delete"       -> KeyCode.DELETE,
      "ins"          -> KeyCode.INSERT,
      "insert"       -> KeyCode.INSERT,
      "home"         -> KeyCode.HOME,
      "end"          -> KeyCode.END,
      "pgup"         -> KeyCode.PAGE_UP,
      "pageup"       -> KeyCode.PAGE_UP,
      "page_up"      -> KeyCode.PAGE_UP,
      "pgdn"         -> KeyCode.PAGE_DOWN,
      "pagedown"     -> KeyCode.PAGE_DOWN,
      "page_down"    -> KeyCode.PAGE_DOWN,
      "up"           -> KeyCode.UP,
      "down"         -> KeyCode.DOWN,
      "left"         -> KeyCode.LEFT,
      "right"        -> KeyCode.RIGHT,
      "\\"           -> KeyCode.BACK_SLASH,
      "backslash"    -> KeyCode.BACK_SLASH,
      "back_slash"   -> KeyCode.BACK_SLASH,
      "/"            -> KeyCode.SLASH,
      "slash"        -> KeyCode.SLASH,
      "."            -> KeyCode.PERIOD,
      "period"       -> KeyCode.PERIOD,
      ","            -> KeyCode.COMMA,
      "comma"        -> KeyCode.COMMA,
      ";"            -> KeyCode.SEMICOLON,
      "semicolon"    -> KeyCode.SEMICOLON,
      "="            -> KeyCode.EQUALS,
      "equals"       -> KeyCode.EQUALS,
      "+"            -> KeyCode.PLUS,
      "plus"         -> KeyCode.PLUS,
      "add"          -> KeyCode.ADD,
      "-"            -> KeyCode.MINUS,
      "minus"        -> KeyCode.MINUS,
      "subtract"     -> KeyCode.SUBTRACT,
      "*"            -> KeyCode.MULTIPLY,
      "asterisk"     -> KeyCode.MULTIPLY,
      "multiply"     -> KeyCode.MULTIPLY,
      "`"            -> KeyCode.BACK_QUOTE,
      "grave"        -> KeyCode.BACK_QUOTE,
      "backquote"    -> KeyCode.BACK_QUOTE,
      "back_quote"   -> KeyCode.BACK_QUOTE,
      "["            -> KeyCode.OPEN_BRACKET,
      "]"            -> KeyCode.CLOSE_BRACKET
    )
    val digits  = (0 to 9).map(d => d.toString -> KeyCode.valueOf(s"DIGIT$d")).toMap
    val letters = ('a' to 'z').map(c => c.toString -> KeyCode.valueOf(c.toUpper.toString)).toMap
    val fnKeys  = (1 to 24).map(n => s"f$n" -> KeyCode.valueOf(s"F$n")).toMap
    val allEnum = KeyCode.values().iterator
      .filter(k => !isPureModifier(k) && k != KeyCode.UNDEFINED)
      .flatMap(k => Seq(k.name().toLowerCase(Locale.ROOT) -> k, k.getName.toLowerCase(Locale.ROOT) -> k))
      .toMap
    allEnum ++ digits ++ letters ++ fnKeys ++ base
  }

  private def normalizeEventCode(code: KeyCode): KeyCode = code match {
    case KeyCode.ASTERISK => KeyCode.MULTIPLY
    case KeyCode.NUMPAD0  => KeyCode.DIGIT0
    case KeyCode.NUMPAD1  => KeyCode.DIGIT1
    case KeyCode.NUMPAD2  => KeyCode.DIGIT2
    case KeyCode.NUMPAD3  => KeyCode.DIGIT3
    case KeyCode.NUMPAD4  => KeyCode.DIGIT4
    case KeyCode.NUMPAD5  => KeyCode.DIGIT5
    case KeyCode.NUMPAD6  => KeyCode.DIGIT6
    case KeyCode.NUMPAD7  => KeyCode.DIGIT7
    case KeyCode.NUMPAD8  => KeyCode.DIGIT8
    case KeyCode.NUMPAD9  => KeyCode.DIGIT9
    case other            => other
  }

  def formatCode(code: KeyCode): String =
    canonicalNames.getOrElse(normalizeEventCode(code), code.getName)

  def fromEvent(event: KeyEvent): Option[KeyChord] = {
    val raw = event.getCode
    if (raw == null || raw == KeyCode.UNDEFINED || isPureModifier(raw)) None
    else Some(KeyChord(normalizeEventCode(raw), KeyModifiers.fromEvent(event)))
  }

  def parse(spec: String): Either[String, KeyChord] = {
    if (spec == null) return Left("KeyChord specification must not be null.")
    val trimmed = spec.trim
    if (trimmed.isEmpty) return Left("KeyChord specification must not be empty.")

    // Split by '+', while allowing '+' itself as the final key token (e.g. "+" or "Ctrl++").
    val tokens = splitTokens(trimmed)
    if (tokens.isEmpty) return Left(s"Invalid KeyChord '$spec'.")

    var ctrl  = false
    var alt   = false
    var shift = false
    var meta  = false

    val modifierTokens = tokens.dropRight(1)
    var modError: Option[String] = None
    modifierTokens.foreach { rawMod =>
      rawMod.toLowerCase(Locale.ROOT) match {
        case "ctrl" | "control"              => ctrl = true
        case "alt" | "option"                => alt = true
        case "shift" | "umschalt"            => shift = true
        case "meta" | "cmd" | "win" | "super" => meta = true
        case "strg"                          => ctrl = true
        case other if modError.isEmpty       =>
          modError = Some(s"Unknown modifier '$other' in KeyChord '$spec'.")
        case _ => ()
      }
    }
    if (modError.nonEmpty) return Left(modError.get)

    val keyToken = tokens.last.toLowerCase(Locale.ROOT)
    parseAliases.get(keyToken) match {
      case Some(code) if !isPureModifier(code) && code != KeyCode.UNDEFINED =>
        Right(KeyChord(normalizeEventCode(code), KeyModifiers(ctrl, alt, shift, meta)))
      case _ =>
        Left(s"Unknown key '${tokens.last}' in KeyChord '$spec'.")
    }
  }

  def unsafeParse(spec: String): KeyChord =
    parse(spec).fold(err => throw new IllegalArgumentException(err), identity)

  private def splitTokens(input: String): Vector[String] =
    if (input == "+") Vector("+")
    else {
      val builder = Vector.newBuilder[String]
      var i       = 0
      val len     = input.length
      var start   = 0
      while (i < len) {
        if (input.charAt(i) == '+') {
          if (i > start) {
            builder += input.substring(start, i).trim
            start = i + 1
          } else if (i == len - 1) {
            builder += "+"
            start = len
          }
        }
        i += 1
      }
      if (start < len) {
        builder += input.substring(start).trim
      }
      builder.result().filter(_.nonEmpty)
    }
}
