package com.anjunar.scalaee.ui.markup

import com.anjunar.scalaee.ui.ssr.UiServer

import scala.concurrent.duration.DurationInt
import scala.concurrent.{Await, ExecutionContext}

object Main {
  def main(args: Array[String]): Unit = {
    // The corpus mounts trees and changes them by hand: one turn of the UI thread (12.5).
    val dispatcher = UiServer.environment().dispatcher
    val corpus     = new Corpus(if (args.contains("played")) PlayedStage.onStrings else ServerStage)
    dispatcher.turn(corpus.sync())
    try {
      Await.result(corpus.async()(using ExecutionContext.global), 1.minute)
      println("CMP|done")
      if (args.contains("bench")) dispatcher.turn(Bench.run())
    } catch { case error: Throwable => println(s"CMP|FAILED|$error") }
  }
}
