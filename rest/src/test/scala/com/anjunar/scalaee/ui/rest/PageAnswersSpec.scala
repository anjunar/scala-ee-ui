package com.anjunar.scalaee.ui.rest

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.rs.WebApplicationException
import com.anjunar.scalaee.rs.client.spi.{ClientEngine, EngineCall, EngineRequest, EngineResponse}
import com.anjunar.scalaee.rs.client.{Client, ClientBuilder, ClientRequestFilter, DeferredCalls, Entity}
import com.anjunar.scalaee.rs.core.Response
import com.anjunar.scalaee.rs.json.mapper.JsonMapperFeature
import org.scalatest.flatspec.AsyncFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.concurrent.{ExecutionContext, Future}

/** 12.8: the answers a page was rendered from, from the server's client to the browser's. */
class PageAnswersSpec extends AsyncFlatSpec with Matchers {

  implicit override def executionContext: ExecutionContext = TestLoop.elsewhere

  private val Server = "http://127.0.0.1:8080"
  private val Site   = "https://notes.example"

  /** Answers elsewhere, as the engines do, and counts what went out. */
  private final class CountingEngine(answer: EngineRequest => (Int, String, String)) extends ClientEngine {
    private val seen            = mutable.ArrayBuffer.empty[String]
    def sent: Seq[String]       = synchronized(seen.toVector)
    def name                    = "counting"
    def canBlock                = false
    def forbidsHeaders          = false
    def await[T](f: Future[T]): T = throw new IllegalStateException("use rx()")
    def send(request: EngineRequest): EngineCall = {
      synchronized(seen += s"${request.method} ${request.uri}")
      val (status, mediaType, body) = answer(request)
      new EngineCall {
        def cancel(): Unit = ()
        val response       = Future {
          val headers = Vector("content-type" -> mediaType, "etag" -> "\"7\"", "x-internal" -> "host-12").filter(_._2.nonEmpty)
          new EngineResponse(status, headers, body.getBytes("UTF-8"), request.uri)
        }(using TestLoop.elsewhere)
      }
    }
  }

  private def notes(request: EngineRequest): (Int, String, String) =
    request.method + " " + request.uri.replaceFirst("^https?://[^/]+", "") match {
      case "GET /notes"        => (200, "application/json", """[{"id":"1","title":"</script><!--<b>"},{"id":"2","title":"Zwei 🌍"}]""")
      case "GET /notes/1"      => (200, "application/json", """{"id":"1","title":"First","version":3}""")
      case "GET /events"       => (200, "text/event-stream", "data: 1\n\n")
      case "GET /picture"      => (200, "image/svg+xml", "<svg/>")
      case "GET /empty"        => (204, "", "")
      case "POST /notes"       => (200, "text/plain", "posted")
      case _                   => (404, "application/problem+json", """{"title":"Not Found","status":404}""")
    }

  private def client(engine: ClientEngine, answers: PageAnswers) =
    ClientBuilder.newBuilder.engine(engine).register(JsonMapperFeature(JsonMapper.permitAll)).register(answers).build()

  /** What the server's client kept of `calls`, as the browser finds it. */
  private def recorded(calls: Client => Future[Any]): Future[PageAnswers] = {
    val answers = PageAnswers.recording(Server + "/")
    calls(client(new CountingEngine(notes), answers)).transform(_ => scala.util.Success(answers))
  }

  "A page's answers" should "serve the browser's calls, so that none goes out twice" in {
    for {
      server <- recorded(c => {
                  val service: DeferredCalls[NoteService] = c.target(Server).calls[NoteService]
                  service(_.list()).zip(service(_.read("1")))
                })
      engine  = new CountingEngine(notes)
      page    = PageAnswers.replaying(server.json, Site)
      service = client(engine, page).target("").calls[NoteService]
      list   <- service(_.list())
      note   <- service(_.read("1"))
      before  = engine.sent
      again  <- service(_.read("1"))
    } yield {
      list.map(_.title.get) shouldBe Seq("</script><!--<b>", "Zwei 🌍")
      note.version.get shouldBe 3
      before shouldBe Nil
      // An answer serves one call: the second is a new question.
      again.title.get shouldBe "First"
      engine.sent shouldBe Seq("GET /notes/1")
      page.isEmpty shouldBe true
    }
  }

  it should "leave every call to the network once the page is taken over" in {
    for {
      server <- recorded(_.target(Server).calls[NoteService].apply(_.list()))
      engine  = new CountingEngine(notes)
      page    = PageAnswers.replaying(server.json, Site)
      _       = page.finish()
      _      <- client(engine, page).target("").calls[NoteService].apply(_.list())
    } yield engine.sent shouldBe Seq("GET /notes")
  }

  it should "repeat a refusal, with its document" in {
    for {
      server <- recorded(_.target(Server).calls[NoteService].apply(_.read("9")))
      engine  = new CountingEngine(notes)
      refused <- client(engine, PageAnswers.replaying(server.json, Site)).target(Site).calls[NoteService].apply(_.read("9")).failed
    } yield {
      engine.sent shouldBe Nil
      refused shouldBe a[WebApplicationException]
      refused.asInstanceOf[WebApplicationException].response.status shouldBe 404
    }
  }

  it should "stand in the document without ending its element, before the end of the body" in {
    recorded(_.target(Server).calls[NoteService].apply(_.list())).map { answers =>
      val html = answers.embedIn("<html><body><p>&lt;/body></p></body></html>")
      html should startWith(s"""<html><body><p>&lt;/body></p><script type="application/json" id="${PageAnswers.ElementId}">[""")
      html should endWith("]</script></body></html>")
      html.split("</script>", -1).length shouldBe 2
      html should not include "<!--"
      PageAnswers.recording(Server).embedIn("<body></body>") shouldBe "<body></body>"
    }
  }

  it should "keep a GET's text, a few of its headers and an empty answer, and nothing else" in {
    val foreign = "https://other.example"
    for {
      answers <- recorded { c =>
                   Future.sequence(
                     Seq("/events", "/picture", "/empty").map(p => c.target(Server + p).request().rx().get[Response]) :+
                       c.target(Server + "/notes").request().rx().post[Response](Entity.text("new")) :+
                       c.target(foreign + "/notes/1").request().rx().get[Response]
                   )
                 }
    } yield {
      // A call to another server keeps its whole address, which is the same in the browser.
      Json.parse(answers.json).asInstanceOf[Json.Arr].elements.map(_.render) should contain theSameElementsAs Seq(
        """["/empty",204,{"etag":"\"7\""},null]""",
        """["https://other.example/notes/1",200,{"content-type":"application/json","etag":"\"7\""},""" +
          """"{\"id\":\"1\",\"title\":\"First\",\"version\":3}"]"""
      )
    }
  }

  it should "see the address the other request filters leave, in whatever order they were registered" in {
    val answers = PageAnswers.recording(Server)
    val absolute: ClientRequestFilter = context => context.uri = Server + context.uri
    val c = ClientBuilder.newBuilder
      .engine(new CountingEngine(notes))
      .register(answers)
      .register(absolute)
      .register(JsonMapperFeature(JsonMapper.permitAll))
      .build()
    c.target("").calls[NoteService].apply(_.read("1")).map(_ => answers.json should startWith("""[["/notes/1",200,"""))
  }

  it should "count what it cannot read as no answer" in {
    Seq("", "{}", "[1]", "[[\"/notes\"]]", "[[\"/notes\",\"200\",{},null]]", "[[\"/notes\",1e99,{},null]]")
      .foreach(json => PageAnswers.replaying(json, Site).isEmpty shouldBe true)
    PageAnswers.inPage().isEmpty shouldBe true
  }
}
