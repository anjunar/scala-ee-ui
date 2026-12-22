package com.anjunar.scalaee.ui.rest

/** The page a program runs in, for [[PageAnswers.inPage]]: none on the JVM. */
private[rest] object Page:
  def take(id: String): Option[(String, String)] = None
