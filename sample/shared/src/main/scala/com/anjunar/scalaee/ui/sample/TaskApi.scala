package com.anjunar.scalaee.ui.sample

import com.anjunar.scalaee.rs.*
import com.anjunar.scalaee.rs.client.RestClient

import scala.concurrent.{ExecutionContext, Future}

/** A task as the server sends and receives it. */
final class TaskData(var id: String = "", var title: String = "", var done: Boolean = false)

/** The task board's REST interface (22.4): a trait of Scala EE JAX-RS. In a browser a result is a `Future`; the proxy
  * is made by the client of each platform, the trait is the same everywhere.
  */
@RestClient @Path("/api/tasks")
trait TaskApi:
  @GET @Produces("application/json")
  def list(): Future[Seq[TaskData]]

  @POST @Consumes("application/json") @Produces("application/json")
  def create(task: TaskData): Future[TaskData]

  @PUT @Path("/{id}") @Consumes("application/json") @Produces("application/json")
  def update(@PathParam id: String, task: TaskData): Future[TaskData]

  @DELETE @Path("/{id}")
  def delete(@PathParam id: String): Future[Unit]

/** Keeps a board in step with the server. The continuations run on `ui`, the executor of the UI thread (the root
  * environment's `executionContext`, 10.1), so they write the holders where the view reads them.
  */
final class TaskSync(board: TaskBoard, api: TaskApi)(using ui: ExecutionContext):

  /** Replaces the board's tasks with the server's. */
  def load(): Future[Unit] =
    api.list().map(found => board.tasks.setAll(found.map(toTask)))

  /** Sends the draft as a new task; the task appears on the board when the server answered. */
  def add(): Future[Unit] =
    if !board.canAdd.get then Future.unit
    else
      val data = new TaskData(title = board.draft.title.get.trim)
      board.draft.clear()
      api.create(data).map(created => board.tasks.add(toTask(created)))

  /** Sends a task's state after it changed. */
  def save(task: Task): Future[Unit] =
    api.update(task.id, new TaskData(task.id, task.title.get, task.done.get)).map(_ => ())

  def remove(task: Task): Future[Unit] =
    api.delete(task.id).map(_ => board.remove(task))

  private def toTask(data: TaskData): Task =
    val task = new Task(data.title, data.id)
    task.done.set(data.done)
    task
