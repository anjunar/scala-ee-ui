package com.anjunar.scalaee.ui.javafx.richtext

import org.scalatest.funsuite.AnyFunSuite

class SyntaxSpec extends AnyFunSuite:
  test("chooses a grammar by extension or file name") {
    assert(Syntax.forFileName("Main.scala").map(_.name).contains("scala"))
    assert(Syntax.forFileName("build.GRADLE").map(_.name).contains("java"))
    assert(Syntax.forFileName("Makefile").map(_.name).contains("shell"))
    assert(Syntax.forFileName("notes.unknown").isEmpty)
  }

  test("tokenizes keywords, strings, comments and numbers without overlap") {
    val scala  = Syntax.forFileName("a.scala").get
    val line   = """val x = "if" + 42 // done"""
    val tokens = scala.tokens(line).map((s, e, k) => line.substring(s, e) -> k)
    assert(tokens.contains("val" -> TokenKind.Keyword))
    assert(tokens.contains("\"if\"" -> TokenKind.Text))
    assert(tokens.contains("42" -> TokenKind.Number))
    assert(tokens.contains("// done" -> TokenKind.Comment))
    assert(!tokens.exists(_._1 == "if"))
  }
