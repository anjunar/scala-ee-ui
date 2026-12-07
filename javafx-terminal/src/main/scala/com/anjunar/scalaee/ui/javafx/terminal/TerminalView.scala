package com.anjunar.scalaee.ui.javafx.terminal

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.control.ControlComponent
import javafx.application.Platform
import javafx.beans.property.{ReadOnlyBooleanProperty, ReadOnlyBooleanWrapper, ReadOnlyStringProperty, ReadOnlyStringWrapper}
import javafx.scene.canvas.Canvas
import javafx.scene.control.{Control, SkinBase}
import javafx.scene.input.{Clipboard, ClipboardContent, KeyCode, KeyEvent, MouseButton, MouseEvent, ScrollEvent}
import javafx.scene.paint.Color
import javafx.scene.text.{Font, FontWeight, Text}

import java.io.{InputStream, OutputStream}
import java.nio.charset.{CharsetDecoder, CodingErrorAction, StandardCharsets}
import java.nio.{ByteBuffer, CharBuffer}
import java.util.concurrent.atomic.AtomicBoolean

/** Colours of a terminal; ANSI colours come from the emulator, these are the defaults. */
final case class TerminalPalette(foreground: Color, background: Color, cursor: Color, selection: Color)

object TerminalPalette:
  val Dark: TerminalPalette  = TerminalPalette(Color.web("#d4d4d4"), Color.web("#14161a"), Color.web("#e8e8e8"), Color.web("#264f78"))
  val Light: TerminalPalette = TerminalPalette(Color.web("#1f2328"), Color.web("#ffffff"), Color.web("#1f2328"), Color.web("#add6ff"))

/** The JavaFX control behind [[TerminalView]] (the one own control scala-jfx allows, §15.2). */
final class TerminalControl extends Control:
  getStyleClass.add("terminal")
  setFocusTraversable(true)
  private[terminal] val emulator = new TerminalEmulator()
  private[terminal] var palette  = TerminalPalette.Dark
  private[terminal] var font     = Font.font("Consolas", 13)
  private[terminal] var scrollOffset = 0 // lines scrolled back into the history
  private[terminal] var selection: Option[((Int, Int), (Int, Int))] = None
  private[terminal] var onResize: (Int, Int) => Unit = (_, _) => ()
  override protected def createDefaultSkin() = new TerminalSkin(this)
  private[terminal] def redraw(): Unit = getSkin match
    case skin: TerminalSkin => skin.paint()
    case _                  => ()

private[terminal] final class TerminalSkin(control: TerminalControl) extends SkinBase[TerminalControl](control):
  private val canvas = new Canvas()
  getChildren.add(canvas)
  private var cellWidth  = 8.0
  private var cellHeight = 16.0
  private var ascent     = 12.0
  measure()

  private def measure(): Unit =
    val probe = new Text("MMMMMMMMMM")
    probe.setFont(control.font)
    val bounds = probe.getLayoutBounds
    cellWidth = math.max(1.0, bounds.getWidth / 10.0)
    cellHeight = math.ceil(math.max(1.0, bounds.getHeight))
    ascent = -bounds.getMinY

  private[terminal] def cellAt(x: Double, y: Double): (Int, Int) =
    val col = math.max(0, math.min(control.emulator.columns - 1, (x / cellWidth).toInt))
    val row = math.max(0, (y / cellHeight).toInt)
    (firstViewRow + math.min(row, control.emulator.rows - 1), col)

  private def firstViewRow: Int = control.emulator.scrollbackSize - control.scrollOffset

  override protected def layoutChildren(x: Double, y: Double, w: Double, h: Double): Unit =
    measure()
    canvas.relocate(x, y)
    canvas.setWidth(w)
    canvas.setHeight(h)
    val columns = math.max(2, (w / cellWidth).toInt)
    val rows    = math.max(1, (h / cellHeight).toInt)
    if columns != control.emulator.columns || rows != control.emulator.rows then
      control.emulator.resize(columns, rows)
      control.onResize(columns, rows)
    paint()

  override protected def computePrefWidth(height: Double, top: Double, right: Double, bottom: Double, left: Double): Double =
    80 * cellWidth + left + right

  override protected def computePrefHeight(width: Double, top: Double, right: Double, bottom: Double, left: Double): Double =
    24 * cellHeight + top + bottom

  private def color(argb: Int): Color =
    Color.rgb((argb >> 16) & 0xff, (argb >> 8) & 0xff, argb & 0xff)

  private def selected(row: Int, col: Int): Boolean =
    control.selection.exists { (a, b) =>
      val (start, end) = if Ordering[(Int, Int)].lteq(a, b) then (a, b) else (b, a)
      Ordering[(Int, Int)].lteq(start, (row, col)) && Ordering[(Int, Int)].lteq((row, col), end)
    }

  def paint(): Unit =
    val g        = canvas.getGraphicsContext2D
    val emulator = control.emulator
    val palette  = control.palette
    g.setFill(palette.background)
    g.fillRect(0, 0, canvas.getWidth, canvas.getHeight)
    val plain = control.font
    val boldFont = Font.font(plain.getFamily, FontWeight.BOLD, plain.getSize)
    val first = firstViewRow
    (0 until emulator.rows).foreach { r =>
      val viewIndex = first + r
      val line = emulator.viewRow(viewIndex)
      val y = r * cellHeight
      line.indices.foreach { c =>
        val cell = line(c)
        var fg = if cell.fg == -1 then palette.foreground else color(cell.fg)
        var bg = if cell.bg == -1 then palette.background else color(cell.bg)
        if cell.inverse then { val t = fg; fg = bg; bg = t }
        if selected(viewIndex, c) then bg = palette.selection
        val x = c * cellWidth
        if bg != palette.background then
          g.setFill(bg)
          g.fillRect(x, y, math.ceil(cellWidth) + 0.5, cellHeight)
        if cell.text != " " then
          g.setFont(if cell.bold then boldFont else plain)
          g.setFill(fg)
          g.fillText(cell.text, x, y + ascent)
        if cell.underline then
          g.setStroke(fg)
          g.strokeLine(x, y + cellHeight - 1.5, x + cellWidth, y + cellHeight - 1.5)
      }
    }
    if emulator.cursorVisible && control.scrollOffset == 0 then
      val x = emulator.cursorColumn * cellWidth
      val y = emulator.cursorRow * cellHeight
      g.setFill(palette.cursor)
      if control.isFocused then
        g.setGlobalAlpha(0.55)
        g.fillRect(x, y, cellWidth, cellHeight)
        g.setGlobalAlpha(1.0)
      else
        g.setStroke(palette.cursor)
        g.strokeRect(x + 0.5, y + 0.5, cellWidth - 1, cellHeight - 1)

/** Terminal control component (§15.2 Nr. 13): bytes from a process are emulated and drawn, keys
  * are encoded as xterm input. Without a real pseudo terminal (`interactive = false`) it echoes and
  * edits a line locally and sends it on Enter.
  */
class TerminalView extends ControlComponent[TerminalControl]:
  private val titleWrapper   = new ReadOnlyStringWrapper("")
  private val runningWrapper = new ReadOnlyBooleanWrapper(false)
  private var input: Option[OutputStream] = None
  private var interactive = true
  private val lineBuffer  = new StringBuilder
  private val stopped     = new AtomicBoolean(false)
  private var dragAnchor: Option[(Int, Int)] = None

  override protected def createNode(): TerminalControl =
    val control = new TerminalControl
    control.emulator.respond = answer => send(answer)
    control.addEventHandler(KeyEvent.KEY_PRESSED, (e: KeyEvent) => onKeyPressed(e))
    control.addEventHandler(KeyEvent.KEY_TYPED, (e: KeyEvent) => onKeyTyped(e))
    control.addEventHandler(ScrollEvent.SCROLL, (e: ScrollEvent) => onScroll(e))
    control.addEventHandler(MouseEvent.MOUSE_PRESSED, (e: MouseEvent) => onMousePressed(e))
    control.addEventHandler(MouseEvent.MOUSE_DRAGGED, (e: MouseEvent) => onMouseDragged(e))
    control
  private def control: TerminalControl = node

  def title: ReadOnlyStringProperty = titleWrapper.getReadOnlyProperty
  def running: ReadOnlyBooleanProperty = runningWrapper.getReadOnlyProperty
  def emulator: TerminalEmulator = control.emulator

  /** Attaches a process: `output` is read on a platform thread (never a virtual thread: native
    * reads pin their carrier), `input` receives keystrokes. `onExit` runs on the FX thread.
    */
  def attach(output: InputStream, inputStream: OutputStream, isInteractive: Boolean, onResize: (Int, Int) => Unit, onExit: () => Unit): Unit =
    input = Some(inputStream)
    interactive = isInteractive
    control.onResize = onResize
    runningWrapper.set(true)
    onResize(control.emulator.columns, control.emulator.rows)
    val reader = Thread.ofPlatform().daemon().name("terminal-reader").start { () =>
      val decoder: CharsetDecoder = StandardCharsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPLACE).onUnmappableCharacter(CodingErrorAction.REPLACE)
      val bytes = new Array[Byte](8192)
      val in    = ByteBuffer.allocate(16384)
      val chars = CharBuffer.allocate(16384)
      try
        var n = output.read(bytes)
        while n >= 0 && !stopped.get() do
          in.put(bytes, 0, n)
          in.flip()
          decoder.decode(in, chars, false)
          in.compact()
          chars.flip()
          val text = chars.toString
          chars.clear()
          if text.nonEmpty then Platform.runLater(() => if !isDisposed then write(text))
          n = output.read(bytes)
      catch case _: java.io.IOException => ()
      Platform.runLater { () =>
        runningWrapper.set(false)
        if !isDisposed then onExit()
      }
    }
    this.ownFx(() => { stopped.set(true); reader.interrupt() })

  /** Feeds text into the emulator as if the process had written it. */
  def write(text: String): Unit =
    val normalized = if interactive then text else text.replace("\r\n", "\n").replace("\n", "\r\n")
    control.emulator.feed(normalized)
    if control.emulator.title != titleWrapper.get then titleWrapper.set(control.emulator.title)
    control.scrollOffset = 0
    control.redraw()

  def setPalette(palette: TerminalPalette): Unit =
    control.palette = palette
    control.redraw()

  def setTerminalFont(font: Font): Unit =
    control.font = font
    control.requestLayout()

  def paste(text: String): Unit =
    if interactive then
      val body = text.replace("\r\n", "\r").replace("\n", "\r")
      send(if control.emulator.bracketedPaste then s"\u001b[200~$body\u001b[201~" else body)
    else text.foreach(ch => typed(ch.toString))

  def copySelection(): Boolean =
    selectedText().exists { text =>
      val content = new ClipboardContent()
      content.putString(text)
      Clipboard.getSystemClipboard.setContent(content)
    }

  private def selectedText(): Option[String] =
    control.selection.map { (a, b) =>
      val ((r1, c1), (r2, c2)) = if Ordering[(Int, Int)].lteq(a, b) then (a, b) else (b, a)
      (r1 to r2).map { r =>
        val line = control.emulator.viewRow(r).map(_.text).mkString
        val from = if r == r1 then c1 else 0
        val to   = if r == r2 then math.min(line.length, c2 + 1) else line.length
        line.substring(math.min(from, to), to).replaceAll("\\s+$", "")
      }.mkString(System.lineSeparator())
    }.filter(_.nonEmpty)

  private def send(text: String): Unit =
    input.foreach { out =>
      try
        out.write(text.getBytes(StandardCharsets.UTF_8))
        out.flush()
      catch case _: java.io.IOException => ()
    }

  private def typed(text: String): Unit =
    if interactive then send(text)
    else
      text match
        case "\r" =>
          control.emulator.feed("\r\n")
          send(lineBuffer.toString + System.lineSeparator())
          lineBuffer.clear()
        case "\u007f" | "\b" =>
          if lineBuffer.nonEmpty then
            lineBuffer.deleteCharAt(lineBuffer.length - 1)
            control.emulator.feed("\b \b")
        case other if other.forall(c => c >= ' ') =>
          lineBuffer.append(other)
          control.emulator.feed(other)
        case other => send(other)
      control.redraw()

  private def onKeyPressed(e: KeyEvent): Unit =
    val app = control.emulator.applicationCursorKeys
    def csi(code: String) = if app then s"\u001bO$code" else s"\u001b[$code"
    def pasteClipboard(): Option[String] =
      Option(Clipboard.getSystemClipboard.getString).foreach(paste)
      Some("")
    val ctrlOnly = e.isControlDown && !e.isShiftDown && !e.isAltDown
    val sequence: Option[String] =
      if e.isControlDown && e.isShiftDown && e.getCode == KeyCode.C then { copySelection(); Some("") }
      else if e.isControlDown && e.isShiftDown && e.getCode == KeyCode.V then pasteClipboard()
      else if e.isShiftDown && !e.isControlDown && e.getCode == KeyCode.INSERT then pasteClipboard()
      // As in Windows Terminal: Ctrl+C copies a selection (and interrupts without one), Ctrl+V pastes.
      else if ctrlOnly && e.getCode == KeyCode.C && control.selection.isDefined && copySelection() then
        control.selection = None
        control.redraw()
        Some("")
      else if ctrlOnly && e.getCode == KeyCode.V && TerminalView.windows then pasteClipboard()
      else e.getCode match
        case KeyCode.ENTER      => Some("\r")
        case KeyCode.BACK_SPACE => Some("\u007f")
        case KeyCode.TAB        => Some(if e.isShiftDown then "\u001b[Z" else "\t")
        case KeyCode.ESCAPE     => Some("\u001b")
        case KeyCode.UP         => Some(csi("A"))
        case KeyCode.DOWN       => Some(csi("B"))
        case KeyCode.RIGHT      => Some(csi("C"))
        case KeyCode.LEFT       => Some(csi("D"))
        case KeyCode.HOME       => Some(csi("H"))
        case KeyCode.END        => Some(csi("F"))
        case KeyCode.INSERT     => Some("\u001b[2~")
        case KeyCode.DELETE     => Some("\u001b[3~")
        case KeyCode.PAGE_UP if e.isShiftDown =>
          scrollBy(control.emulator.rows - 1); Some("")
        case KeyCode.PAGE_DOWN if e.isShiftDown =>
          scrollBy(-(control.emulator.rows - 1)); Some("")
        case KeyCode.PAGE_UP    => Some("\u001b[5~")
        case KeyCode.PAGE_DOWN  => Some("\u001b[6~")
        case code if code.isFunctionKey =>
          val n = code.ordinal() - KeyCode.F1.ordinal() + 1
          Some(n match
            case 1 => "\u001bOP"
            case 2 => "\u001bOQ"
            case 3 => "\u001bOR"
            case 4 => "\u001bOS"
            case 5 => "\u001b[15~"
            case 6 => "\u001b[17~"
            case 7 => "\u001b[18~"
            case 8 => "\u001b[19~"
            case 9 => "\u001b[20~"
            case 10 => "\u001b[21~"
            case 11 => "\u001b[23~"
            case _ => "\u001b[24~")
        case code if e.isControlDown && !e.isAltDown && code.isLetterKey =>
          Some(((code.getName.charAt(0).toUpper - 'A') + 1).toChar.toString)
        case _ => None
    sequence.foreach { seq =>
      if seq.nonEmpty then
        control.selection = None
        typed(seq)
      e.consume()
    }

  private def onKeyTyped(e: KeyEvent): Unit =
    val ch = e.getCharacter
    if ch != null && ch.nonEmpty && !e.isControlDown && ch.forall(c => c >= ' ' && c != '\u007f') then
      control.selection = None
      typed(if e.isAltDown && interactive then "\u001b" + ch else ch)
      e.consume()

  private def scrollBy(lines: Int): Unit =
    val max = control.emulator.scrollbackSize
    control.scrollOffset = math.max(0, math.min(max, control.scrollOffset + lines))
    control.redraw()

  private def onScroll(e: ScrollEvent): Unit =
    scrollBy(math.round(e.getDeltaY / 40.0).toInt * 3)
    e.consume()

  private def cellAt(e: MouseEvent): Option[(Int, Int)] =
    control.getSkin match
      case skin: TerminalSkin => Some(skin.cellAt(e.getX, e.getY))
      case _                  => None

  private def onMousePressed(e: MouseEvent): Unit =
    control.requestFocus()
    if e.getButton == MouseButton.PRIMARY then
      dragAnchor = cellAt(e)
      control.selection = None
      control.redraw()
    else if e.getButton == MouseButton.SECONDARY then
      if !copySelection() then Option(Clipboard.getSystemClipboard.getString).foreach(paste)
      control.selection = None
      control.redraw()

  private def onMouseDragged(e: MouseEvent): Unit =
    for anchor <- dragAnchor; cell <- cellAt(e) do
      control.selection = Some(anchor -> cell)
      control.redraw()

object TerminalView:
  private[terminal] val windows: Boolean =
    System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows")

  def terminalView(body: TerminalView ?=> Unit = (_: TerminalView) ?=> ())(using AbstractComponent): TerminalView =
    DslLayer.child(new TerminalView)(body)
