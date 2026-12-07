package com.anjunar.scalaee.ui.conformance

import scala.scalajs.js

/** Scala.js hands `main` no arguments; Node.js has them in `process.argv` after the runtime and the script. */
object Platform:
  def args(received: Array[String]): Seq[String] =
    js.Dynamic.global.process.argv.asInstanceOf[js.Array[String]].toSeq.drop(2)

  def allocatedBytes(): Long  = -1L
  def usedHeapAfterGc(): Long = -1L
