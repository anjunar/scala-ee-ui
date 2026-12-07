package com.anjunar.scalaee.ui.javafx.terminal

import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.component.Runtime
import java.io.{ByteArrayOutputStream, PipedInputStream, PipedOutputStream}
import java.nio.charset.StandardCharsets

import com.anjunar.scalaee.ui.javafx.layout.VBox
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.runOnFxAndWait
import com.anjunar.scalaee.ui.javafx.terminal.TerminalView.terminalView
import javafx.event.Event
import javafx.scene.input.{Clipboard, ClipboardContent, KeyCode, KeyEvent}
import org.scalatest.funsuite.AnyFunSuite

class TerminalViewKeysSpec extends AnyFunSuite:

  private def press(target: javafx.scene.Node, code: KeyCode, shift: Boolean = false, control: Boolean = false): Unit =
    Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, control, false, false))

  test("the clipboard is pasted with Shift+Insert, and with Ctrl+V on Windows") {
    runOnFxAndWait() {
      val root = FxRuntime.mountRoot(new VBox)
      given VBox = root
      val sent = new ByteArrayOutputStream()
      val output = new PipedInputStream(new PipedOutputStream())
      try
        val term = terminalView()
        term.attach(output, sent, isInteractive = true, (_, _) => (), () => ())
        val content = new ClipboardContent()
        content.putString("dir")
        Clipboard.getSystemClipboard.setContent(content)

        press(term.node, KeyCode.INSERT, shift = true)
        assert(sent.toString(StandardCharsets.UTF_8) == "dir")

        sent.reset()
        press(term.node, KeyCode.V, control = true)
        val expected = if TerminalView.windows then "dir" else "\u0016"
        assert(sent.toString(StandardCharsets.UTF_8) == expected)

        // Without a selection Ctrl+C still interrupts.
        sent.reset()
        press(term.node, KeyCode.C, control = true)
        assert(sent.toString(StandardCharsets.UTF_8) == "\u0003")
      finally
        output.close()
        Runtime.unmount(root)
    }
  }
