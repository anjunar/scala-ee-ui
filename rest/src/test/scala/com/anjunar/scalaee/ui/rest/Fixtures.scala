package com.anjunar.scalaee.ui.rest

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.rs.*
import com.anjunar.scalaee.rs.client.spi.{ClientEngine, EngineCall, EngineFailure, EngineRequest, EngineResponse}
import com.anjunar.scalaee.rs.client.{Cancellation, RestClient}
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, PendingWork}
import com.anjunar.scalaee.ui.testkit.headless.{HContainer, HNode}
import com.anjunar.scalaee.validation.constraints.NotBlank

import scala.collection.mutable
import scala.concurrent.{Future, Promise}

@reflect final class Note:
  val id: Property[String]                 = Property("")
  @NotBlank val title: Property[String]    = Property("")
  val version: Property[Int]               = Property(0)

@RestClient @Path("/notes")
trait NoteApi:
  @GET @Path("/{id}") @Produces("application/json")
  def read(@PathParam id: String, cancel: Cancellation): Future[Note]

  @GET @Produces("application/json")
  def list(): Future[Seq[Note]]

  @PUT @Path("/{id}") @Consumes("application/json") @Produces("application/json")
  def save(@PathParam id: String, note: Json, cancel: Cancellation): Future[Json]

/** The same service as one trait for both sides (since 1.1, A-U6; JAX-RS 11.3): @Path and no @RestClient, written
  * without `Future`, as the server's resource class implements it; a component calls it through `DeferredCalls`.
  */
@Path("/notes")
trait NoteService:
  @GET @Path("/{id}") @Produces("application/json")
  def read(@PathParam id: String): Note

  @GET @Produces("application/json")
  def list(): Seq[Note]

/** A server behind the client's engine SPI (JAX-RS 11.4): it holds each call until the suite releases it, then answers
  * elsewhere, in a later turn on Scala.js and on another thread on the JVM. A cancelled call fails as the engines fail it.
  */
final class HeldEngine(answer: EngineRequest => (Int, String, String)) extends ClientEngine:
  final class Held(val request: EngineRequest):
    val promise          = Promise[EngineResponse]()
    @volatile var cancelled = false
    def release(): Unit = TestLoop.elsewhere.execute { () =>
      val (status, mediaType, body) = answer(request)
      val _ = promise.trySuccess(new EngineResponse(status, Vector("content-type" -> mediaType), body.getBytes("UTF-8"), request.uri))
    }

  val calls = mutable.ArrayBuffer.empty[Held]
  def last: Held = synchronized(calls.last)

  def name: String          = "held"
  def canBlock: Boolean     = false
  def forbidsHeaders: Boolean = false
  def send(request: EngineRequest): EngineCall =
    val held = new Held(request)
    synchronized(calls += held)
    new EngineCall:
      def response: Future[EngineResponse] = held.promise.future
      def cancel(): Unit =
        held.cancelled = true
        val _ = held.promise.tryFailure(new EngineFailure("cancelled", "by the caller"))
  def await[T](future: Future[T]): T = throw new IllegalStateException("use rx()")

/** A root host that waits, as a render's does (D4). */
final class WaitingScreen extends AbstractComponent with HContainer with PendingWork:
  val containerNode: HNode                                     = new HNode("screen", 0)
  override private[ui] def createHostNode(): HostNode | Null  = containerNode
  val tasks                                                    = mutable.ArrayBuffer.empty[Future[Unit]]
  def await(task: Future[Unit]): Unit                          = tasks += task
