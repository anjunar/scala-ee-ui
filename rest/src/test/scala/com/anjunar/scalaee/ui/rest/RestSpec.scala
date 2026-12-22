package com.anjunar.scalaee.ui.rest

import com.anjunar.scalaee.cdi.se.SeContainerInitializer
import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.{JsonMapper, View}
import com.anjunar.scalaee.rs.client.spi.EngineRequest
import com.anjunar.scalaee.rs.client.{ClientBuilder, CancelledException, DeferredCalls}
import com.anjunar.scalaee.rs.json.mapper.JsonMapperFeature
import com.anjunar.scalaee.ui.cdi.{RenderScopes, RootScope}
import com.anjunar.scalaee.ui.component.{Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.forms.{Control, FormController, ServerViolation, ServerViolationException}
import com.anjunar.scalaee.ui.testkit.headless.{Box, RecordingErrors}
import org.scalatest.flatspec.AsyncFlatSpec
import org.scalatest.matchers.should.Matchers

/** A form controller that records what a session hands it. */
final class RecordingForm extends FormController:
  var violations: Seq[ServerViolation] = Nil
  var cleared                          = 0
  def prefix: String                                             = ""
  def register(field: Control[?]): Unit                          = ()
  def unregister(field: Control[?]): Unit                        = ()
  def validateBindings(): Seq[String]                            = Nil
  def setServerViolations(found: Seq[ServerViolation]): Unit     = violations = found
  def clearErrors(): Unit                                        = { cleared += 1; violations = Nil }
  def resetInteractionState(): Unit                              = ()

class RestSpec extends AsyncFlatSpec with Matchers {

  // The suite composes the calls' futures on the loop that completes them: on Scala.js the event loop itself.
  implicit override def executionContext: scala.concurrent.ExecutionContext = TestLoop.elsewhere

  // The container's runtime is found by the thread's class loader: here the suite's, on the thread that ends a test any.
  SeContainerInitializer()

  private def notes(request: EngineRequest): (Int, String, String) = {
    val path = request.uri.replaceFirst("^https?://[^/]+", "")
    (request.method, path) match {
      case ("GET", "/notes/1") => (200, "application/json", """{"id":"1","title":"First","version":3}""")
      case ("GET", "/notes")   => (200, "application/json", """[{"id":"1","title":"First"},{"id":"2","title":"Second"}]""")
      case ("PUT", "/notes/1") =>
        val sent    = Json.parse(request.body.fold("{}")(new String(_, "UTF-8"))).asInstanceOf[Json.Obj]
        val title   = sent.get("title").collect { case Json.Str(s) => s }.getOrElse("")
        val version = sent.get("version").collect { case n: Json.Num => n.toBigDecimal.toInt }.getOrElse(0)
        if (title.trim.isEmpty)
          (422, "application/problem+json",
            """{"title":"Unprocessable Content","status":422,"errors":[{"path":["title"],"code":"constraint","message":"must not be blank","template":"{com.anjunar.scalaee.validation.constraints.NotBlank.message}","constraint":"NotBlank","parameters":{}}]}""")
        else (200, "application/json", s"""{"id":"1","title":"$title","version":${version + 1}}""")
      case _ => (404, "text/plain", "")
    }
  }

  private final class Fixture(scope: Option[RootScope] = None) {
    val engine      = new HeldEngine(notes)
    val base        = new UiEnvironment(TestLoop.dispatcher, new RecordingErrors, checkThreads = false)
    val environment = scope.fold(base)(_.environment(base))
    val screen      = new WaitingScreen
    val root        = DslLayer.root(new Box, screen, environment) {}
    def client(filters: AnyRef*) = {
      val builder = ClientBuilder.newBuilder.engine(engine).register(JsonMapperFeature(JsonMapper.permitAll))
      filters.foreach(f => builder.register(f))
      builder.build()
    }
    val api: NoteApi = client().target("http://server").proxy[NoteApi]
    val service: DeferredCalls[NoteService] = client().target("http://server").calls[NoteService]
  }

  "A call of a component" should "go through the proxy, deliver on the UI thread, and hold the render until it is applied" in {
    val f       = new Fixture()
    var onUi    = false
    var applied = ""
    val title = Calls.call(c => f.api.read("1", c)) { note =>
      onUi = TestLoop.dispatcher.isUiThread
      applied = note.title.get
      applied
    }(using f.root)
    f.engine.last.request.uri shouldBe "http://server/notes/1"
    f.screen.tasks should have size 1
    f.engine.last.release()
    for {
      t <- title
      _ <- f.screen.tasks.head
    } yield {
      t shouldBe "First"
      onUi shouldBe true
      applied shouldBe "First"
    }
  }

  it should "be cancelled with its component, and deliver nothing" in {
    val f   = new Fixture()
    var ran = false
    val result = Calls.call(c => f.api.read("1", c))(_ => ran = true)(using f.root)
    val held   = f.engine.last
    Runtime.unmount(f.root)
    held.cancelled shouldBe true
    result.failed.map { error =>
      error shouldBe a[CancelledException]
      ran shouldBe false
    }
  }

  "Latest" should "cancel the call before, and deliver only the newest, also where a call ignores its cancellation" in {
    val f      = new Fixture()
    val latest = Latest(using f.root)
    val first  = latest.call(_ => f.api.list())(_.size)
    val ignored = f.engine.last
    val second = latest.call(c => f.api.read("1", c))(_.title.get)
    ignored.release()
    f.engine.last.release()
    for {
      error <- first.failed
      title <- second
    } yield {
      error shouldBe a[CancelledException]
      title shouldBe "First"
    }
  }

  "A deferred call of a service's trait" should "deliver on the UI thread and hold the render, as a proxy's call does" in {
    val f       = new Fixture()
    var onUi    = false
    val title = Calls.call(f.service)(_.read("1")) { note =>
      onUi = TestLoop.dispatcher.isUiThread
      note.title.get
    }(using f.root)
    f.engine.last.request.uri shouldBe "http://server/notes/1"
    f.screen.tasks should have size 1
    f.engine.last.release()
    for {
      t <- title
      _ <- f.screen.tasks.head
    } yield {
      t shouldBe "First"
      onUi shouldBe true
    }
  }

  it should "be cancelled with its component through the call's Cancellation, and deliver nothing" in {
    val f   = new Fixture()
    var ran = false
    val result = Calls.callTry(f.service)(_.list())(_ => ran = true)(using f.root)
    val held   = f.engine.last
    held.request.uri shouldBe "http://server/notes"
    Runtime.unmount(f.root)
    held.cancelled shouldBe true
    result.failed.map { error =>
      error shouldBe a[CancelledException]
      ran shouldBe false
    }
  }

  it should "be superseded through Latest" in {
    val f      = new Fixture()
    val latest = Latest(using f.root)
    val first  = latest.call(f.service)(_.list())(_.size)
    val held   = f.engine.last
    val second = latest.callTry(f.service)(_.read("1"))(_.map(_.title.get))
    held.cancelled shouldBe true
    f.engine.last.release()
    for {
      error <- first.failed
      title <- second
    } yield {
      error shouldBe a[CancelledException]
      title.get shouldBe "First"
    }
  }

  "A form session" should "send the document, merge the answer into the same holders, and route a refusal's violations" in {
    val f    = new Fixture()
    val note = new Note
    note.id.set("1"); note.title.set("First"); note.version.set(3)
    val title   = note.title
    val session = FormSession(note, JsonMapper.permitAll, View.all[Note])
    val form    = new RecordingForm
    session.isChanged shouldBe false
    note.title.set("Second")
    session.isChanged shouldBe true
    val saved = session.submit((document, c) => f.api.save("1", document, c), form)(using f.root)
    f.engine.last.release()
    saved.flatMap { model =>
      (model eq note) shouldBe true
      (note.title eq title) shouldBe true
      note.version.get shouldBe 4
      session.isChanged shouldBe false
      form.cleared shouldBe 1
      note.title.set("  ")
      val refused = session.submit((document, c) => f.api.save("1", document, c), form)(using f.root)
      f.engine.last.release()
      refused.failed.map { error =>
        error shouldBe a[ServerViolationException]
        form.violations.map(v => (v.path, v.message, v.constraint)) shouldBe Seq((Seq("title"), "must not be blank", Some("NotBlank")))
        session.reset()
        note.title.get shouldBe "Second"
        session.isChanged shouldBe false
      }
    }
  }

  "The render's request filter" should "resolve against the render's origin and carry its cookie; in a page, change nothing" in {
    val container = SeContainerInitializer().initialize()
    val scopes    = new RenderScopes(container)
    val request   = container.select[RenderRequest].get
    val scope     = scopes.begin()
    scope.run(request.begin("http://127.0.0.1:4187/", Seq("Cookie" -> "user=ada", "X-Other" -> "kept back")))
    val f   = new Fixture(Some(scope))
    val api = f.client(RenderRequestFilter(request)).target("").proxy[NoteApi]
    val rendered = scope.run(Calls.call(c => api.read("1", c))(_.title.get)(using f.root))
    val sent     = f.engine.last.request
    f.engine.last.release()
    rendered.map { title =>
      title shouldBe "First"
      sent.uri shouldBe "http://127.0.0.1:4187/notes/1"
      sent.headers.collect { case (n, v) if n.equalsIgnoreCase("cookie") => v } shouldBe Seq("user=ada")
      sent.headers.exists(_._1.equalsIgnoreCase("x-other")) shouldBe false
      scope.close()
      val page = RootScope.page(container)
      val g    = new Fixture()
      val pageApi = g.client(RenderRequestFilter(request)).target("").proxy[NoteApi]
      val _ = Calls.call(c => pageApi.read("1", c))(_ => ())(using g.root)
      val inPage = g.engine.last.request
      page.close()
      container.close()
      inPage.uri shouldBe "/notes/1"
      inPage.headers.exists(_._1.equalsIgnoreCase("cookie")) shouldBe false
    }
  }

  it should "carry the render's headers only to the render's own origin" in {
    val container = SeContainerInitializer().initialize()
    val scopes    = new RenderScopes(container)
    val request   = container.select[RenderRequest].get
    val scope     = scopes.begin()
    scope.run(request.begin("http://127.0.0.1:4187", Seq("Cookie" -> "user=ada", "Authorization" -> "Bearer secret")))
    val f = new Fixture(Some(scope))
    def sent(base: String): (scala.concurrent.Future[Unit], EngineRequest) = {
      val api  = f.client(RenderRequestFilter(request)).target(base).proxy[NoteApi]
      val done = scope.run(Calls.call(c => api.read("1", c))(_ => ())(using f.root))
      val held = f.engine.last
      held.release()
      (done, held.request)
    }
    def carried(r: EngineRequest): Seq[String] =
      r.headers.collect { case (n, _) if n.equalsIgnoreCase("cookie") || n.equalsIgnoreCase("authorization") => n.toLowerCase }
    val calls = Seq("http://127.0.0.1:4187", "http://other.example:4187", "http://127.0.0.1:41870", "https://127.0.0.1:4187")
      .map(sent)
    scala.concurrent.Future.sequence(calls.map(_._1)).map { _ =>
      scope.close()
      container.close()
      val Seq(own, foreign, port, scheme) = calls.map(_._2): @unchecked
      carried(own).sorted shouldBe Seq("authorization", "cookie")
      foreign.uri shouldBe "http://other.example:4187/notes/1"
      Seq(foreign, port, scheme).map(carried) shouldBe Seq(Nil, Nil, Nil)
      RenderRequestFilter.sameOrigin("HTTP://127.0.0.1:4187/notes", "http://127.0.0.1:4187") shouldBe true
      RenderRequestFilter.sameOrigin("http://127.0.0.1:4187?q=1", "http://127.0.0.1:4187") shouldBe true
      RenderRequestFilter.sameOrigin("http://127.0.0.1:4187", "http://127.0.0.1:4187") shouldBe true
      RenderRequestFilter.sameOrigin("http://127.0.0.1:4187@other.example/", "http://127.0.0.1:4187") shouldBe false
      RenderRequestFilter.sameOrigin("http://127.0.0.1:418", "http://127.0.0.1:4187") shouldBe false
    }
  }
}
