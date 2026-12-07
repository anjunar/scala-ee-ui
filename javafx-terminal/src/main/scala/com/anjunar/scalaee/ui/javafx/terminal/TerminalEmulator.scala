package com.anjunar.scalaee.ui.javafx.terminal

import scala.collection.mutable

/** One screen cell: a character (a full code point as String for surrogate pairs) and its style.
  * Colours are ARGB; `-1` means the palette default.
  */
final case class TerminalCell(text: String, fg: Int, bg: Int, bold: Boolean, underline: Boolean, inverse: Boolean)

object TerminalCell:
  val Blank: TerminalCell = TerminalCell(" ", -1, -1, false, false, false)

/** Pure VT100/xterm subset state machine: no JavaFX, so it is testable without a toolkit.
  * Handles printable text with autowrap, C0 controls, CSI cursor/erase/scroll/insert/delete/SGR
  * (16, 256 and true colours), DEC private modes (cursor visibility, alternate screen, autowrap),
  * scroll regions, save/restore cursor, OSC titles and device status reports.
  */
final class TerminalEmulator(initialColumns: Int = 80, initialRows: Int = 24, val scrollbackLimit: Int = 5000):
  private var cols  = math.max(1, initialColumns)
  private var lines = math.max(1, initialRows)

  private var main: Array[Array[TerminalCell]] = blankScreen(cols, lines)
  private var alt: Array[Array[TerminalCell]]  = blankScreen(cols, lines)
  private var useAlt                           = false
  private val history                          = mutable.ArrayBuffer.empty[Array[TerminalCell]]

  private var cx = 0
  private var cy = 0
  private var pendingWrap = false
  private var savedCursor = (0, 0)
  private var top    = 0
  private var bottom = lines - 1
  private var autowrap = true

  private var fg = -1
  private var bg = -1
  private var bold = false
  private var underline = false
  private var inverse = false

  var cursorVisible: Boolean = true
  var title: String = ""
  var applicationCursorKeys: Boolean = false
  var bracketedPaste: Boolean = false

  /** Answers to queries (DSR, DA) that must go back to the program. */
  var respond: String => Unit = _ => ()
  /** Called on BEL. */
  var bell: () => Unit = () => ()

  def columns: Int = cols
  def rows: Int = lines
  def cursorColumn: Int = cx
  def cursorRow: Int = cy
  def scrollbackSize: Int = if useAlt then 0 else history.size
  def alternateScreen: Boolean = useAlt

  private def screen: Array[Array[TerminalCell]] = if useAlt then alt else main

  /** A screen row, `0 until rows`. */
  def row(index: Int): Array[TerminalCell] = screen(index)

  /** Row `index` of the combined view: scrollback lines first, then the screen. */
  def viewRow(index: Int): Array[TerminalCell] =
    val back = scrollbackSize
    if index < back then history(index) else screen(index - back)

  def rowText(index: Int): String = screen(index).map(_.text).mkString.replaceAll("\\s+$", "")

  def viewRowText(index: Int): String = viewRow(index).map(_.text).mkString.replaceAll("\\s+$", "")

  private def blankScreen(c: Int, r: Int): Array[Array[TerminalCell]] = Array.fill(r)(blankRow(c))
  private def blankRow(c: Int): Array[TerminalCell] = Array.fill(c)(blankCell)
  private def blankCell: TerminalCell =
    if bg == -1 then TerminalCell.Blank else TerminalCell(" ", -1, bg, false, false, false)

  def resize(newColumns: Int, newRows: Int): Unit =
    val c = math.max(1, newColumns)
    val r = math.max(1, newRows)
    if c != cols || r != lines then
      def adapt(old: Array[Array[TerminalCell]], keepBottom: Boolean): Array[Array[TerminalCell]] =
        val widened = old.map(line => if line.length >= c then line.take(c) else line ++ Array.fill(c - line.length)(TerminalCell.Blank))
        if widened.length > r then
          if keepBottom then
            // Lines above the cursor move into the scrollback, as terminals do when shrinking.
            val push = math.max(0, cy - (r - 1))
            widened.take(push).foreach(addHistory)
            widened.slice(push, push + r)
          else widened.take(r)
        else widened ++ Array.fill(r - widened.length)(Array.fill(c)(TerminalCell.Blank))
      val shift = math.max(0, cy - (r - 1))
      main = adapt(main, keepBottom = true)
      alt = adapt(alt, keepBottom = false)
      cols = c
      lines = r
      cy = math.max(0, math.min(cy - shift, r - 1))
      cx = math.min(cx, c - 1)
      top = 0
      bottom = r - 1
      pendingWrap = false

  private def addHistory(line: Array[TerminalCell]): Unit =
    history += line
    if history.size > scrollbackLimit then history.remove(0, history.size - scrollbackLimit)

  // --- parser -------------------------------------------------------------------------------

  private enum State:
    case Ground, Escape, Csi, Osc, OscEscape, Charset

  private var state = State.Ground
  private val params = new StringBuilder
  private val osc = new StringBuilder

  def feed(text: String): Unit =
    var i = 0
    while i < text.length do
      val ch = text.charAt(i)
      if Character.isHighSurrogate(ch) && i + 1 < text.length then
        process(text.substring(i, i + 2))
        i += 2
      else
        process(ch.toString)
        i += 1

  private def process(s: String): Unit =
    val ch = s.charAt(0)
    state match
      case State.Ground =>
        if ch == '\u001b' then state = State.Escape
        else if ch < ' ' || ch == '\u007f' then control(ch)
        else put(s)
      case State.Escape =>
        ch match
          case '[' =>
            params.clear()
            state = State.Csi
          case ']' =>
            osc.clear()
            state = State.Osc
          case '(' | ')' | '*' | '+' => state = State.Charset
          case '7' => saveCursor(); state = State.Ground
          case '8' => restoreCursor(); state = State.Ground
          case 'D' => lineFeed(); state = State.Ground
          case 'E' => cx = 0; lineFeed(); state = State.Ground
          case 'M' => reverseIndex(); state = State.Ground
          case 'c' => reset(); state = State.Ground
          case _   => state = State.Ground
      case State.Charset => state = State.Ground
      case State.Csi =>
        if ch >= '@' && ch <= '~' then
          state = State.Ground
          csi(params.toString, ch)
        else if ch == '\u001b' then state = State.Escape
        else if ch < ' ' then control(ch)
        else params.append(ch)
      case State.Osc =>
        if ch == '\u0007' then
          finishOsc()
        else if ch == '\u001b' then state = State.OscEscape
        else osc.append(s)
      case State.OscEscape =>
        if ch == '\\' then finishOsc() else
          state = State.Escape
          process(s)

  private def finishOsc(): Unit =
    state = State.Ground
    val text = osc.toString
    val semi = text.indexOf(';')
    if semi > 0 then
      text.substring(0, semi) match
        case "0" | "2" => title = text.substring(semi + 1)
        case _         => ()

  private def control(ch: Char): Unit = ch match
    case '\r'     => cx = 0; pendingWrap = false
    case '\n' | '\u000b' | '\u000c' => lineFeed()
    case '\b'     => if cx > 0 then cx -= 1; pendingWrap = false
    case '\t'     => cx = math.min(cols - 1, (cx / 8 + 1) * 8); pendingWrap = false
    case '\u0007' => bell()
    case _        => ()

  private def put(s: String): Unit =
    if pendingWrap && autowrap then
      cx = 0
      lineFeed()
    pendingWrap = false
    screen(cy)(cx) = TerminalCell(s, fg, bg, bold, underline, inverse)
    if cx < cols - 1 then cx += 1
    else pendingWrap = true

  private def lineFeed(): Unit =
    pendingWrap = false
    if cy == bottom then scrollUp(1)
    else if cy < lines - 1 then cy += 1

  private def reverseIndex(): Unit =
    if cy == top then scrollDown(1) else if cy > 0 then cy -= 1

  private def scrollUp(n: Int): Unit =
    val scr = screen
    (0 until math.min(n, bottom - top + 1)).foreach { _ =>
      if top == 0 && !useAlt then addHistory(scr(top))
      System.arraycopy(scr, top + 1, scr, top, bottom - top)
      scr(bottom) = blankRow(cols)
    }

  private def scrollDown(n: Int): Unit =
    val scr = screen
    (0 until math.min(n, bottom - top + 1)).foreach { _ =>
      System.arraycopy(scr, top, scr, top + 1, bottom - top)
      scr(top) = blankRow(cols)
    }

  private def saveCursor(): Unit = savedCursor = (cx, cy)
  private def restoreCursor(): Unit =
    cx = math.min(savedCursor._1, cols - 1)
    cy = math.min(savedCursor._2, lines - 1)
    pendingWrap = false

  private def reset(): Unit =
    main = blankScreen(cols, lines)
    alt = blankScreen(cols, lines)
    useAlt = false
    cx = 0; cy = 0; top = 0; bottom = lines - 1
    fg = -1; bg = -1; bold = false; underline = false; inverse = false
    cursorVisible = true

  private def csi(raw: String, command: Char): Unit =
    val priv = raw.startsWith("?")
    val body = raw.dropWhile(c => c == '?' || c == '>' || c == '=' || c == '!')
    val args = if body.isEmpty then Vector.empty else body.split(';').toVector.map(p => p.takeWhile(_.isDigit).toIntOption.getOrElse(0))
    def arg(i: Int, default: Int): Int = args.lift(i).filter(_ != 0).getOrElse(default)
    pendingWrap = false
    command match
      case 'A' => cy = math.max(if cy >= top then top else 0, cy - arg(0, 1))
      case 'B' => cy = math.min(if cy <= bottom then bottom else lines - 1, cy + arg(0, 1))
      case 'C' => cx = math.min(cols - 1, cx + arg(0, 1))
      case 'D' => cx = math.max(0, cx - arg(0, 1))
      case 'E' => cx = 0; cy = math.min(lines - 1, cy + arg(0, 1))
      case 'F' => cx = 0; cy = math.max(0, cy - arg(0, 1))
      case 'G' | '`' => cx = math.min(cols - 1, arg(0, 1) - 1)
      case 'd' => cy = math.min(lines - 1, arg(0, 1) - 1)
      case 'H' | 'f' =>
        cy = math.min(lines - 1, arg(0, 1) - 1)
        cx = math.min(cols - 1, arg(1, 1) - 1)
      case 'J' => eraseDisplay(args.headOption.getOrElse(0))
      case 'K' => eraseLine(args.headOption.getOrElse(0))
      case 'X' =>
        val n = arg(0, 1)
        (cx until math.min(cols, cx + n)).foreach(i => screen(cy)(i) = blankCell)
      case 'P' =>
        val n = math.min(arg(0, 1), cols - cx)
        val line = screen(cy)
        System.arraycopy(line, cx + n, line, cx, cols - cx - n)
        (cols - n until cols).foreach(i => line(i) = blankCell)
      case '@' =>
        val n = math.min(arg(0, 1), cols - cx)
        val line = screen(cy)
        System.arraycopy(line, cx, line, cx + n, cols - cx - n)
        (cx until cx + n).foreach(i => line(i) = blankCell)
      case 'L' =>
        if cy >= top && cy <= bottom then
          val saved = top
          top = cy
          scrollDown(arg(0, 1))
          top = saved
      case 'M' =>
        if cy >= top && cy <= bottom then
          val saved = top
          top = cy
          val n = arg(0, 1)
          val scr = screen
          (0 until math.min(n, bottom - top + 1)).foreach { _ =>
            System.arraycopy(scr, top + 1, scr, top, bottom - top)
            scr(bottom) = blankRow(cols)
          }
          top = saved
      case 'S' => scrollUp(arg(0, 1))
      case 'T' => scrollDown(arg(0, 1))
      case 'r' =>
        top = math.max(0, arg(0, 1) - 1)
        bottom = math.min(lines - 1, arg(1, lines) - 1)
        if top >= bottom then { top = 0; bottom = lines - 1 }
        cx = 0; cy = 0
      case 's' => saveCursor()
      case 'u' => restoreCursor()
      case 'm' => sgr(if args.isEmpty then Vector(0) else args)
      case 'n' =>
        if args.headOption.contains(6) then respond(s"\u001b[${cy + 1};${cx + 1}R")
        else if args.headOption.contains(5) then respond("\u001b[0n")
      case 'c' => if !raw.startsWith(">") then respond("\u001b[?1;2c")
      case 'h' | 'l' if priv => args.foreach(mode => privateMode(mode, command == 'h'))
      case _ => ()

  private def privateMode(mode: Int, on: Boolean): Unit = mode match
    case 1    => applicationCursorKeys = on
    case 7    => autowrap = on
    case 25   => cursorVisible = on
    case 2004 => bracketedPaste = on
    case 47 | 1047 | 1049 =>
      if on && !useAlt then
        if mode == 1049 then saveCursor()
        alt = blankScreen(cols, lines)
        useAlt = true
      else if !on && useAlt then
        useAlt = false
        if mode == 1049 then restoreCursor()
    case _ => ()

  private def eraseDisplay(mode: Int): Unit =
    val scr = screen
    mode match
      case 0 =>
        eraseLine(0)
        (cy + 1 until lines).foreach(i => scr(i) = blankRow(cols))
      case 1 =>
        eraseLine(1)
        (0 until cy).foreach(i => scr(i) = blankRow(cols))
      case 2 => (0 until lines).foreach(i => scr(i) = blankRow(cols))
      case 3 =>
        (0 until lines).foreach(i => scr(i) = blankRow(cols))
        history.clear()
      case _ => ()

  private def eraseLine(mode: Int): Unit =
    val line = screen(cy)
    val range = mode match
      case 0 => cx until cols
      case 1 => 0 to math.min(cx, cols - 1)
      case _ => 0 until cols
    range.foreach(i => line(i) = blankCell)

  private def sgr(args: Vector[Int]): Unit =
    var i = 0
    while i < args.length do
      args(i) match
        case 0 => fg = -1; bg = -1; bold = false; underline = false; inverse = false
        case 1 => bold = true
        case 4 => underline = true
        case 7 => inverse = true
        case 22 => bold = false
        case 24 => underline = false
        case 27 => inverse = false
        case n if n >= 30 && n <= 37 => fg = TerminalEmulator.ansi(n - 30)
        case 39 => fg = -1
        case n if n >= 40 && n <= 47 => bg = TerminalEmulator.ansi(n - 40)
        case 49 => bg = -1
        case n if n >= 90 && n <= 97 => fg = TerminalEmulator.ansi(n - 90 + 8)
        case n if n >= 100 && n <= 107 => bg = TerminalEmulator.ansi(n - 100 + 8)
        case n @ (38 | 48) =>
          val color =
            if args.lift(i + 1).contains(5) then
              val c = args.lift(i + 2).map(TerminalEmulator.xterm256)
              i += 2
              c
            else if args.lift(i + 1).contains(2) then
              val c = for r <- args.lift(i + 2); g <- args.lift(i + 3); b <- args.lift(i + 4)
                yield 0xff000000 | (r & 0xff) << 16 | (g & 0xff) << 8 | (b & 0xff)
              i += 4
              c
            else None
          color.foreach(c => if n == 38 then fg = c else bg = c)
        case _ => ()
      i += 1

object TerminalEmulator:
  private val base16 = Array(
    0x1e1e1e, 0xcd3131, 0x0dbc79, 0xe5e510, 0x2472c8, 0xbc3fbc, 0x11a8cd, 0xe5e5e5,
    0x666666, 0xf14c4c, 0x23d18b, 0xf5f543, 0x3b8eea, 0xd670d6, 0x29b8db, 0xffffff
  )

  def ansi(index: Int): Int = 0xff000000 | base16(index & 15)

  def xterm256(index: Int): Int =
    val n = math.max(0, math.min(255, index))
    if n < 16 then ansi(n)
    else if n < 232 then
      val v = n - 16
      def level(x: Int) = if x == 0 then 0 else 55 + x * 40
      0xff000000 | level(v / 36) << 16 | level((v / 6) % 6) << 8 | level(v % 6)
    else
      val g = 8 + (n - 232) * 10
      0xff000000 | g << 16 | g << 8 | g
