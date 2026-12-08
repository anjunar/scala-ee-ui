package com.anjunar.scalaee.ui.sample.web

import com.anjunar.scalaee.cdi.context.RequestScoped
import com.anjunar.scalaee.cdi.inject.{Produces, Singleton}
import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.rs.client.{ClientBuilder, DeferredCalls}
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
// same call; Add, Done and Remove ask the server first. Each call is a deferred call of the shared trait that belongs to
// the page (1.1, A-U6): `Calls.call(tasks)(_.list())(sync.loaded)`, cancelled when the page goes.

/** The board of one request: a page's in the browser, a render's on the server (2.0, 10.3). */
trait TaskSession {
  def board: TaskBoard
}

@RequestScoped class TaskSessionState extends TaskSession {
  private val current       = new TaskBoard
  def board: TaskBoard      = current
}

/** The client and the deferred calls of `TaskApi` (UI5, D8; 1.1, A-U6): the render's request filter makes the page's
  * relative address absolute on the server and carries the user's cookie there.
  */
@Singleton object TaskBeans {
  @Produces @Singleton def tasks(request: RenderRequest): DeferredCalls[TaskApi] =
    ClientBuilder.newBuilder
      .register(JsonMapperFeature(JsonMapper.permitAll))
      .register(RenderRequestFilter(request))
      .build()
      .target("")
      .calls[TaskApi]
}

/** The task board loaded from the server, kept in step with it. */
final class TaskPage extends ElementComponent {
  val tagName = "div"

  override def compose(): Unit = {
    given ExecutionContext = environment.executionContext
    val board   = inject[TaskSession](using this).board
    val tasks   = inject[DeferredCalls[TaskApi]](using this)
    val factory = inject[ValidatorFactory](using this)
    val sync    = new TaskSync(board, tasks)
    val page    = this
    val actions = new TaskActions {
      def add(): Unit = sync.takeDraft().foreach { data =>
        val _ = Calls.call(tasks)(_.create(data))(sync.added)(using page)
      }
      def toggle(task: Task): Unit = {
        task.done.set(!task.done.get)
        val _ = Calls.call(tasks)(_.update(task.id, sync.dataOf(task)))(_ => ())(using page)
      }
      def remove(task: Task): Unit = { val _ = Calls.call(tasks)(_.delete(task.id))(_ => board.remove(task))(using page) }
    }
    DslLayer.render(this) {
      classes = "task-page"
      fetch(() => Calls.call(tasks)(_.list())(sync.loaded)(using page)) { _ =>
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
