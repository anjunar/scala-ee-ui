package com.anjunar.scalaee.ui.sample

import com.anjunar.scalaee.rs.*
import com.anjunar.scalaee.rs.client.DeferredCalls

import scala.concurrent.{ExecutionContext, Future}

/** A task as the server sends and receives it. */
final class TaskData(var id: String = "", var title: String = "", var done: Boolean = false)

/** The task board's REST interface (22.4): one trait for both sides (1.1, A-U6; JAX-RS 5.3, 11.3). The server's resource
  * class implements it, written without `Future` (sample/server's `MemoryTaskApi`); a client calls it through the
  * deferred calls of JAX-RS's client, `client.target(base).calls[TaskApi]`, whose results are `Future`s on every
  * platform, in a browser too. No `@RestClient`: no proxy is made of it.
  */
@Path("/api/tasks")
trait TaskApi:
  @GET @Produces("application/json")
  def list(): Seq[TaskData]

  @POST @Consumes("application/json") @Produces("application/json")
  def create(task: TaskData): TaskData

  @PUT @Path("/{id}") @Consumes("application/json") @Produces("application/json")
  def update(@PathParam id: String, task: TaskData): TaskData

  @DELETE @Path("/{id}")
  def delete(@PathParam id: String): Unit

/** Keeps a board in step with the server through the deferred calls of `TaskApi`. The continuations run on `ui`, the
  * executor of the UI thread (the root environment's `executionContext`, 10.1), so they write the holders where the view
  * reads them.
  *
  * The board's side of each call is public as well (`loaded`, `takeDraft`, `added`, `dataOf`), for a view that sends the
  * call itself so that the call belongs to a component, as the web page does through Scala EE UI's `Calls`
  * (sample/web): `Calls.call(tasks)(_.list())(sync.loaded)`.
  */
final class TaskSync(board: TaskBoard, api: DeferredCalls[TaskApi])(using ui: ExecutionContext):

  /** Replaces the board's tasks with the server's. */
  def load(): Future[Unit] =
    api(_.list()).map(loaded)

  /** Sends the draft as a new task; the task appears on the board when the server answered. */
  def add(): Future[Unit] =
    takeDraft() match
      case None       => Future.unit
      case Some(data) => api(_.create(data)).map(added)

  /** Sends a task's state after it changed. */
  def save(task: Task): Future[Unit] =
    api(_.update(task.id, dataOf(task))).map(_ => ())

  def remove(task: Task): Future[Unit] =
    api(_.delete(task.id)).map(_ => board.remove(task))

  /** The server's tasks in place of the board's. */
  def loaded(found: Seq[TaskData]): Unit =
    board.tasks.setAll(found.map(toTask))

  /** The draft as the new task to send, the form cleared; none while the draft cannot be added. */
  def takeDraft(): Option[TaskData] =
    if !board.canAdd.get then None
    else
      val data = new TaskData(title = board.draft.title.get.trim)
      board.draft.clear()
      Some(data)

  /** The task the server created, with its id, on the board. */
  def added(created: TaskData): Unit =
    board.tasks.add(toTask(created))

  /** A task's state as it is sent. */
  def dataOf(task: Task): TaskData =
    new TaskData(task.id, task.title.get, task.done.get)

  private def toTask(data: TaskData): Task =
    val task = new Task(data.title, data.id)
    task.done.set(data.done)
    task
