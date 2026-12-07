package com.anjunar.scalaee.ui.sample.check

import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.rs.client.ClientBuilder
import com.anjunar.scalaee.rs.json.mapper.JsonMapperFeature
import com.anjunar.scalaee.ui.component.*
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.sample.*
import com.anjunar.scalaee.ui.statement.foreach
import com.anjunar.scalaee.ui.testkit.ManualDispatcher
import com.anjunar.scalaee.ui.testkit.conformance.Conformance
import com.anjunar.scalaee.ui.testkit.headless.*
import com.anjunar.scalaee.validation.ValidatorFactory
import com.anjunar.scalaee.validation.property.{LiveValidation, PropertyValueAccess}

import scala.collection.mutable
import scala.concurrent.Future

// The sample's check (ARCHITECTURE 22.4): the shared module rendered on the headless backend through a view written in
// its DSL, its form validated live and as a server would, its REST interface made into a proxy, and its
// synchronisation run against an in-memory server on the UI thread's executor. The same program on the JVM and on
// Node.js; sampleCheck compares the two logs.

/** The headless view of the task board: the shape every platform's view has (8.4). */
final class TaskView(board: TaskBoard, factory: ValidatorFactory) extends AbstractCustomComponent:
  var add: Button | Null = null

  override def compose(): Unit =
    val live = LiveValidation(board.draft, factory.validator)
    own(Subscription.onClose(live.close()))
    DslLayer.render(this) {
      box {
        field { bindValue(board.draft.title) }
        foreach(live.messages("title"))(message => leaf(message))
        add = button("Add") {
          enabled(board.canAdd)
          onActivate(board.add())
        }
      }
      leaf(board.open.map(count => s"$count open"))
      box {
        foreach(board.tasks) { task =>
          box {
            leaf(task.title)
            button("Remove")(onActivate(board.remove(task)))
          }
        }
      }
    }

/** The server of the synchronisation scenario: the trait implemented in memory, answering at once. */
final class MemoryTaskApi extends TaskApi:
  private val stored = mutable.ArrayBuffer(new TaskData("1", "Read the draft", true), new TaskData("2", "Write the report"))
  private var next   = 3
  val calls          = mutable.ArrayBuffer.empty[String]

  private def copy(t: TaskData) = new TaskData(t.id, t.title, t.done)

  def list(): Future[Seq[TaskData]] =
    calls += "GET /api/tasks"
    Future.successful(stored.toSeq.map(copy))

  def create(task: TaskData): Future[TaskData] =
    calls += s"POST /api/tasks \"${task.title}\""
    val created = new TaskData(next.toString, task.title, task.done)
    next += 1
    stored += created
    Future.successful(copy(created))

  def update(id: String, task: TaskData): Future[TaskData] =
    calls += s"PUT /api/tasks/$id done=${task.done}"
    stored.indexWhere(_.id == id) match
      case -1 => Future.failed(new NoSuchElementException(s"task $id"))
      case i =>
        stored(i) = copy(task)
        Future.successful(copy(task))

  def delete(id: String): Future[Unit] =
    calls += s"DELETE /api/tasks/$id"
    stored.filterInPlace(_.id != id)
    Future.unit

object Main:
  def main(args: Array[String]): Unit =
    Headless.sink = op => println(s"    $op")
    val c = new Conformance(HeadlessProbe, println)
    import c.*

    val factory = ValidatorFactory.builder.valueAccess(PropertyValueAccess.default).build()

    def mount(board: TaskBoard): (Box, TaskView, ManualDispatcher, UiEnvironment) =
      val dispatcher  = new ManualDispatcher
      val environment = new UiEnvironment(dispatcher, new RecordingErrors)
      var view: TaskView = null
      val root = DslLayer.root(new Box, new Screen, environment) {
        view = DslLayer.child(new TaskView(board, factory)) {}
      }
      (root, view, dispatcher, environment)

    // The root holds the view; the view holds the form's box, the count and the list's box.
    def part(root: Box, index: Int): AbstractComponent = root.children.head.children(index)

    def fieldOf(root: Box): Field = part(root, 0).children.head.asInstanceOf[Field]

    def messages(root: Box): Seq[String] =
      part(root, 0).asInstanceOf[Box].node.kids.filter(_.kind == "leaf").map(_.text)

    def shown(root: Box): String = HeadlessProbe.tree(root.node).render

    plain("the view renders the board: a field with its messages, Add, the count, the list") {
      val board         = new TaskBoard
      val (root, _, _, _) = mount(board)
      line(s"  tree ${shown(root)}")
      check(shown(root) == "box[box[field, leaf\"must not be blank\", button\"Add\"], leaf\"0 open\", box]",
        "an empty draft: the constraint's message, Add disabled, nothing open")
    }

    plain("typing a title enables Add; Add adds the task and clears the form") {
      val board               = new TaskBoard
      val (root, view, _, _)  = mount(board)
      val field               = fieldOf(root)
      field.edit("Buy milk")
      check(board.draft.title.get == "Buy milk" && view.add.nn.enabled, "the draft holds the text; Add is enabled")
      check(!shown(root).contains("must not be blank"), "the message is gone")
      view.add.nn.activate()
      line(s"  tree ${shown(root)}")
      check(board.tasks.size == 1 && board.tasks(0).title.get == "Buy milk", "one task")
      check(field.node.text == "" && !view.add.nn.enabled, "the form is cleared and Add disabled again")
      check(shown(root).contains("leaf\"1 open\""), "one open")
    }

    plain("live validation: the form's constraints decide what the view shows") {
      val board              = new TaskBoard
      val (root, view, _, _) = mount(board)
      val field              = fieldOf(root)
      field.edit("x" * (TaskForm.MaxTitle + 1))
      line(s"  messages ${messages(root).mkString(" | ")}")
      check(messages(root).size == 1 && !view.add.nn.enabled, "a title that is too long: one message, Add disabled")
      view.add.nn.activate()
      check(board.tasks.isEmpty, "and a disabled button raises nothing")
      field.edit("Pay rent")
      check(view.add.nn.enabled && shown(root).startsWith("box[box[field\"Pay rent\", button\"Add\"]"), "a valid title: no message, Add enabled")
    }

    plain("the model's own writes reach the view: done, remove") {
      val board              = new TaskBoard
      val (root, view, _, _) = mount(board)
      val field              = fieldOf(root)
      Headless.quiet = true
      Seq("one", "two", "three").foreach { t =>
        field.edit(t)
        view.add.nn.activate()
      }
      Headless.quiet = false
      check(shown(root).contains("leaf\"3 open\""), "three open")
      var m = Headless.mark()
      board.tasks(1).done.set(true)
      check(Headless.since(m).size == 1 && Headless.since(m).head.endsWith(" = \"2 open\""), "a task done: one write, the count")
      def all(c: AbstractComponent): Seq[AbstractComponent] = c +: c.children.flatMap(all)
      val removes = all(part(root, 2)).collect { case b: Button if b.node.text == "Remove" => b }
      m = Headless.mark()
      removes.head.activate()
      line(s"  tree ${shown(root)}")
      check(board.tasks.snapshot.map(_.title.get) == Vector("two", "three") && Headless.count(m, "detach") == 1, "Remove: the task and its row go")
    }

    plain("the validator checks the form as a server would") {
      val form = new TaskForm
      form.note.set("n" * (TaskForm.MaxNote + 1))
      val violations = factory.validator.validate(form)
      violations.lines.foreach(l => line(s"  $l"))
      check(violations.size == 2, "a blank title and a note that is too long")
      form.title.set("ok")
      form.note.set("")
      check(factory.validator.validate(form).isEmpty, "a valid form: none")
    }

    plain("the REST interface: the client makes its proxy, so the trait has no problem (JAX-RS 11.3)") {
      val client = ClientBuilder.newBuilder.register(JsonMapperFeature(JsonMapper.permitAll)).build()
      val e      = attempt(client.target("http://localhost:9").proxy[TaskApi])
      line(s"  ${describe(e)}")
      check(e == null, "the proxy is made")
    }

    plain("synchronisation: the server's answers are applied on the UI thread, in a batch") {
      val board                     = new TaskBoard
      val (root, view, dispatcher, environment) = mount(board)
      val api                       = new MemoryTaskApi
      val sync                      = new TaskSync(board, api)(using environment.executionContext)
      val _                         = sync.load()
      check(board.tasks.isEmpty, "nothing before the UI thread is free")
      dispatcher.runPending()
      check(board.tasks.snapshot.map(_.title.get) == Vector("Read the draft", "Write the report") && shown(root).contains("leaf\"1 open\""),
        "then the server's tasks, one open")
      fieldOf(root).edit("Ship UI1")
      val _ = sync.add()
      check(board.draft.title.get == "" && board.tasks.size == 2, "the draft is sent and cleared; the task waits for the answer")
      dispatcher.runPending()
      check(board.tasks.snapshot.map(t => s"${t.id} ${t.title.get}") == Vector("1 Read the draft", "2 Write the report", "3 Ship UI1"), "the answer adds it with the server's id")
      val first = board.tasks(1)
      first.done.set(true)
      val _ = sync.save(first)
      val _ = sync.remove(board.tasks(0))
      dispatcher.runPending()
      api.calls.foreach(call => line(s"  $call"))
      check(board.tasks.snapshot.map(_.id) == Vector("2", "3") && shown(root).contains("leaf\"1 open\""), "saved and removed")
      check(view.add.nn.isBound && dispatcher.uncaught.isEmpty, "no failure reached the dispatcher")
    }

    Headless.sink = _ => ()
    println(s"== ${c.checks} checks, ${c.failures} failed")
