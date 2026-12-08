package com.anjunar.scalaee.ui.sample.server

import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.reflection.Reflection
import com.anjunar.scalaee.rs.NotFoundException
import com.anjunar.scalaee.rs.client.DeferredCalls
import com.anjunar.scalaee.rs.json.mapper.JsonMapperFeature
import com.anjunar.scalaee.rs.model.ResourceMethod
import com.anjunar.scalaee.rs.runtime.RestApplication
import com.anjunar.scalaee.rs.runtime.spi.{InstanceFactory, Lease}
import com.anjunar.scalaee.rs.testkit.{RestTestKit, RestTestServer}
import com.anjunar.scalaee.ui.sample.{TaskApi, TaskData}

import scala.collection.mutable

// The sample's server in memory (ARCHITECTURE 22.4; 1.1, the stack plan's A-U6): the shared trait implemented as a
// resource class implements it, without `Future`, and put on JAX-RS's test kit, whose client sends in the same process.
// sample-check runs it on the JVM and on Node.js, the JavaFX suite on the FX thread.

/** The tasks the server keeps, and the calls it was given, in the order they came. */
final class MemoryTaskApi extends TaskApi:
  private val stored = mutable.ArrayBuffer(new TaskData("1", "Read the draft", true), new TaskData("2", "Write the report"))
  private var next   = 3
  val calls          = mutable.ArrayBuffer.empty[String]

  private def copy(t: TaskData) = new TaskData(t.id, t.title, t.done)

  def list(): Seq[TaskData] =
    calls += "GET /api/tasks"
    stored.toSeq.map(copy)

  def create(task: TaskData): TaskData =
    calls += s"POST /api/tasks \"${task.title}\""
    val created = new TaskData(next.toString, task.title, task.done)
    next += 1
    stored += created
    copy(created)

  def update(id: String, task: TaskData): TaskData =
    calls += s"PUT /api/tasks/$id done=${task.done}"
    stored.indexWhere(_.id == id) match
      case -1 => throw new NotFoundException(s"task $id")
      case i =>
        stored(i) = copy(task)
        copy(task)

  def delete(id: String): Unit =
    calls += s"DELETE /api/tasks/$id"
    stored.filterInPlace(_.id != id)

/** `MemoryTaskApi` on the test kit's floor, one instance for every request so that its tasks last, and `tasks`, the
  * deferred calls of the shared trait to it through the client every view uses. A call is answered before it returns
  * (the test kit's `autoRun`); its continuation runs where the caller's executor runs it, on the UI thread of a view.
  */
final class TaskServer:
  val api: MemoryTaskApi = new MemoryTaskApi

  private val one: InstanceFactory = new InstanceFactory:
    override def lease(method: ResourceMethod): Lease = new Lease:
      def instance: Any   = api
      def release(): Unit = ()

  val server: RestTestServer = RestTestKit.deploy(
    RestApplication.builder
      .resources(Reflection.registry.forClass(classOf[MemoryTaskApi]).getOrElse(sys.error("MemoryTaskApi is not described")))
      .register(JsonMapperFeature(JsonMapper.permitAll))
      .instances(one)
  )

  val tasks: DeferredCalls[TaskApi] =
    server.clientBuilder.register(JsonMapperFeature(JsonMapper.permitAll)).build().target(server.baseUri.toString).calls[TaskApi]
