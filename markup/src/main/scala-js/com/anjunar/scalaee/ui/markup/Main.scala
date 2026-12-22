package com.anjunar.scalaee.ui.markup

import scala.concurrent.ExecutionContext
import scala.scalajs.js

object Main {
  def main(args: Array[String]): Unit = {
    given ExecutionContext = scala.scalajs.concurrent.JSExecutionContext.queue
    Corpus.sync()
    Corpus
      .async()
      .map { _ =>
        println("CMP|done")
        // A Scala.js main receives no arguments: the command line is Node's own.
        if (js.Dynamic.global.process.argv.asInstanceOf[js.Array[String]].contains("bench")) Bench.run()
      }
      .failed
      .foreach(error => println(s"CMP|FAILED|$error"))
  }
}
