package com.anjunar.scalaee.ui.markup

import scala.concurrent.ExecutionContext
import scala.scalajs.js

object Main {
  def main(args: Array[String]): Unit = {
    given ExecutionContext = scala.scalajs.concurrent.JSExecutionContext.queue
    // A Scala.js main receives no arguments: the command line is Node's own.
    val arguments = js.Dynamic.global.process.argv.asInstanceOf[js.Array[String]]
    val corpus    = new Corpus(if (arguments.contains("played")) PlayedStage.onStrings else ServerStage)
    corpus.sync()
    corpus
      .async()
      .map { _ =>
        println("CMP|done")
        if (arguments.contains("bench")) Bench.run()
      }
      .failed
      .foreach(error => println(s"CMP|FAILED|$error"))
  }
}
