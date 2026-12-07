package com.anjunar.scalaee.ui.javafx.terminal

import org.scalatest.funsuite.AnyFunSuite

class TerminalEmulatorSpec extends AnyFunSuite:
  test("prints text, wraps at the right margin and scrolls into the history") {
    val t = new TerminalEmulator(5, 2)
    t.feed("abcdefg\r\nxy\r\nz")
    assert(t.rowText(0) == "xy")
    assert(t.rowText(1) == "z")
    assert(t.scrollbackSize == 2)
    assert(t.viewRowText(0) == "abcde")
    assert(t.viewRowText(1) == "fg")
  }

  test("cursor movement, erase and SGR colours") {
    val t = new TerminalEmulator(10, 3)
    t.feed("hello\u001b[1;1HJ\u001b[2Kx")
    assert(t.rowText(0) == " x")
    t.feed("\u001b[2;3H\u001b[31mR\u001b[0m")
    assert(t.row(1)(2).text == "R")
    assert(t.row(1)(2).fg == TerminalEmulator.ansi(1))
    assert(t.row(1)(3).fg == -1)
    t.feed("\u001b[38;2;1;2;3mT")
    assert(t.row(1)(3).fg == (0xff000000 | 0x010203))
  }

  test("answers cursor position reports and keeps the alternate screen apart") {
    val t = new TerminalEmulator(10, 3)
    var answer = ""
    t.respond = a => answer = a
    t.feed("ab\u001b[6n")
    assert(answer == "\u001b[1;3R")
    t.feed("\u001b[?1049hALT")
    assert(t.alternateScreen && t.rowText(0) == "  ALT")
    t.feed("\u001b[?1049l")
    assert(!t.alternateScreen && t.rowText(0) == "ab")
  }

  test("OSC sets the title and resize keeps the cursor line visible") {
    val t = new TerminalEmulator(10, 4)
    t.feed("\u001b]0;my title\u0007")
    assert(t.title == "my title")
    t.feed("1\r\n2\r\n3\r\n4")
    t.resize(10, 2)
    assert(t.rowText(1) == "4")
    assert(t.scrollbackSize == 2)
  }
