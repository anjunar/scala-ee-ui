package com.anjunar.scalaee.ui.sample.web

import com.anjunar.scalaee.cdi.context.RequestScoped
import com.anjunar.scalaee.cdi.inject.{Produces, Singleton}
import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.rs.client.ClientBuilder
import com.anjunar.scalaee.rs.json.mapper.JsonMapperFeature
import com.anjunar.scalaee.ui.cdi.inject
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ClassDsl.*
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.FetchComponent.fetch
import com.anjunar.scalaee.ui.html.Paragraph.paragraph
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.rest.{Calls, RenderRequest, RenderRequestFilter}
import com.anjunar.scalaee.ui.sample.{Task, TaskApi, TaskBoard, TaskSync}
import com.anjunar.scalaee.validation.ValidatorFactory

import scala.concurrent.ExecutionContext

// The sample's data page (UI5, 22.1): the task board whose services are beans and whose data comes through the JAX-RS
// client. The server renders it for the request's user and waits for the call; the browser hydrates it, waiting for the
// same call; Add, Done and Remove ask the server first.

/** The board of one request: a page's in the browser, a render's on the server (2.0, 10.3). */
trait TaskSession {
  def board: TaskBoard
}

@RequestScoped class TaskSessionState extends TaskSession {
  private val current       = new TaskBoard
  def board: TaskBoard      = current
}

/** The client and the proxy of `TaskApi` (UI5, D8): the render's request filter makes the page's relative address
  * absolute on the server and carries the user's cookie there.
  */
@Singleton object TaskBeans {
  @Produces @Singleton def tasks(request: RenderRequest): TaskApi =
    ClientBuilder.newBuilder
      .register(JsonMapperFeature(JsonMapper.permitAll))
      .register(RenderRequestFilter(request))
      .build()
      .target("")
      .proxy[TaskApi]
}

/** The task board loaded from the server, kept in step with it. */
final class TaskPage extends ElementComponent {
  val tagName = "div"

  override def compose(): Unit = {
    given ExecutionContext = environment.executionContext
    val board   = inject[TaskSession](using this).board
    val api     = inject[TaskApi](using this)
    val factory = inject[ValidatorFactory](using this)
    val sync    = new TaskSync(board, api)
    val page    = this
    val actions = new TaskActions {
      def add(): Unit = { val _ = Calls.call(_ => sync.add())(_ => ())(using page) }
      def toggle(task: Task): Unit = {
        task.done.set(!task.done.get)
        val _ = Calls.call(_ => sync.save(task))(_ => ())(using page)
      }
      def remove(task: Task): Unit = { val _ = Calls.call(_ => sync.remove(task))(_ => ())(using page) }
    }
    DslLayer.render(this) {
      classes = "task-page"
      fetch(() => Calls.call(_ => sync.load())(_ => ())(using page)) { _ =>
        DslLayer.child(new TaskBoardView(board, factory, actions)) {}
      } { error =>
        paragraph {
          classes = "load-failed"
          text(s"The tasks could not be loaded: ${error.getMessage}") {}
        }
      }
    }
  }
}
