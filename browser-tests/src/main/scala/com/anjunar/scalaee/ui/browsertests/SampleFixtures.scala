package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.ui.browser.{EventLoopDispatcher, UiBrowser}
import com.anjunar.scalaee.ui.sample.{Task, TaskBoard}
import com.anjunar.scalaee.ui.sample.web.TaskBoardView
import com.anjunar.scalaee.ui.ssr.UiServer
import com.anjunar.scalaee.validation.ValidatorFactory
import com.anjunar.scalaee.validation.property.PropertyValueAccess
import org.scalajs.dom

import scala.concurrent.ExecutionContext
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

// The slice of UI2 (22.1, MS4): the sample's web view rendered by the server on Node.js (npm/browser-tests/server.mjs
// calls `sampleServer`), hydrated in the browser and updated there (`sampleClient`, test/sample.spec.mjs).

private object SampleBoard {
  lazy val factory: ValidatorFactory = ValidatorFactory.builder.valueAccess(PropertyValueAccess.default).build()

  /** The board both sides start from: what a server would have loaded for the request. */
  def seeded(): TaskBoard = {
    val board = new TaskBoard
    val plan  = new Task("Write the plan", "1")
    plan.done.set(true)
    board.tasks.addAll(Seq(plan, new Task("Port the browser", "2"), new Task("Hydrate the sample", "3")))
    board
  }
}

@JSExportTopLevel("sampleServer")
object SampleServer {

  /** The page's content as the server renders it. */
  @JSExport def render(): String =
    UiServer.renderToString()(new TaskBoardView(SampleBoard.seeded(), SampleBoard.factory))
}

@JSExportTopLevel("sampleClient")
object SampleClient {
  private given ExecutionContext = EventLoopDispatcher.executionContext

  private var board: TaskBoard = null

  /** Hydrates the server's markup in `container`; the promise completes with the hydration. */
  @JSExport def hydrate(container: dom.Element): js.Promise[Unit] = {
    board = SampleBoard.seeded()
    UiBrowser.hydrate(container)(new TaskBoardView(board, SampleBoard.factory)).complete().toJSPromise
  }

  /** A client render of the same board, for the comparison with the hydrated DOM. */
  @JSExport def render(container: dom.Element): Unit = {
    val _ = UiBrowser.render(container)(new TaskBoardView(SampleBoard.seeded(), SampleBoard.factory))
  }

  /** The hydrated board's model, as the view model sees it. */
  @JSExport def model(): js.Array[String] =
    board.tasks.snapshot.map(task => s"${task.title.get}${if (task.done.get) " (done)" else ""}").toJSArray

  @JSExport def draft(): String = board.draft.title.get
}
