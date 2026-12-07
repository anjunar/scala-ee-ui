package com.anjunar.scalaee.ui.sample.javafx

import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.javafx.fx.FxEnvironment
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.{forceCssAndLayout, runOnFxAndWait}
import com.anjunar.scalaee.ui.sample.{TaskApi, TaskBoard, TaskData, TaskForm, TaskSync}
import com.anjunar.scalaee.validation.ValidatorFactory
import com.anjunar.scalaee.validation.property.PropertyValueAccess
import javafx.css.PseudoClass
import javafx.scene.Node
import javafx.scene.control.{Button as FxButton, Label as FxLabel}
import javafx.scene.layout.{HBox as FxHBox, Pane}
import javafx.scene.text.Text
import javafx.stage.Stage
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.concurrent.{ExecutionContext, Future}
import scala.jdk.CollectionConverters.*

// The sample's JavaFX view (22.4, G7): the scenarios of sample/check's headless view, on JavaFX's nodes and the FX
// thread. The shared module is the one the web view and the check use, unchanged.
class TaskBoardFxViewSpec extends AnyFlatSpec with Matchers {

  private val factory = ValidatorFactory.builder.valueAccess(PropertyValueAccess.default).build()
  private val css     = classOf[TaskBoardFxView].getResource("tasks.css").toExternalForm

  /** Mounts the view in a stage that is not shown, runs `check` on the FX thread, and unmounts it. */
  private def withView[A](board: TaskBoard, actions: (TaskBoard, ExecutionContext) => TaskActions | Null = (_, _) => null)(
      check: TaskBoardFxView => A
  ): A = {
    var view: TaskBoardFxView = null
    val stage = runOnFxAndWait() {
      val environment = FxEnvironment()
      FxRuntime.mountRootStage(new Stage(), "Tasks", 420, 520, stylesheets = Seq(css), show = false, environment = environment) {
        view = new TaskBoardFxView(board, factory, actions(board, environment.executionContext))
        view
      }
    }
    try check(view)
    finally runOnFxAndWait()(Runtime.unmount(stage))
  }

  private def messages(view: TaskBoardFxView): Seq[String] =
    labelsUnder(view.title.node.getParent.getParent, "message")

  private def labelsUnder(node: Node, styleClass: String): Seq[String] = node match {
    case label: FxLabel if label.getStyleClass.contains(styleClass) => Seq(label.getText)
    case pane: Pane                                                 => pane.getChildren.asScala.toSeq.flatMap(labelsUnder(_, styleClass))
    case _                                                          => Nil
  }

  private def open(view: TaskBoardFxView): String = labelsUnder(view.tasks.node.getParent, "open").head

  private def rows(view: TaskBoardFxView): Seq[FxHBox] = view.tasks.node.getChildren.asScala.toSeq.collect { case row: FxHBox => row }

  private def titleOf(row: FxHBox): String = row.getChildren.get(0).asInstanceOf[FxLabel].getText

  private def buttonOf(row: FxHBox, text: String): FxButton =
    row.getChildren.asScala.collectFirst { case b: FxButton if b.getText == text => b }.get

  "The JavaFX view" should "render the board: a field with its messages, Add, the count, the list" in {
    withView(new TaskBoard) { view =>
      runOnFxAndWait() {
        view.title.node.getText shouldBe ""
        messages(view) shouldBe Seq("must not be blank")
        view.add.node.isDisable shouldBe true
        open(view) shouldBe "0 open"
        rows(view) shouldBe empty
      }
    }
  }

  it should "enable Add once a title is typed, and add the task and clear the form" in {
    val board = new TaskBoard
    withView(board) { view =>
      runOnFxAndWait() {
        view.title.node.setText("Buy milk")
        board.draft.title.get shouldBe "Buy milk"
        view.add.node.isDisable shouldBe false
        messages(view) shouldBe empty

        view.add.node.fire()
        board.tasks.snapshot.map(_.title.get) shouldBe Vector("Buy milk")
        rows(view).map(titleOf) shouldBe Seq("Buy milk")
        view.title.node.getText shouldBe ""
        view.add.node.isDisable shouldBe true
        open(view) shouldBe "1 open"
      }
    }
  }

  it should "show what the form's constraints say" in {
    withView(new TaskBoard) { view =>
      runOnFxAndWait() {
        view.title.node.setText("x" * (TaskForm.MaxTitle + 1))
        messages(view) should have size 1
        view.add.node.isDisable shouldBe true

        view.title.node.setText("Pay rent")
        messages(view) shouldBe empty
        view.add.node.isDisable shouldBe false
      }
    }
  }

  it should "show the model's own writes: a task done, and one removed" in {
    val board = new TaskBoard
    withView(board) { view =>
      runOnFxAndWait() {
        Seq("one", "two", "three").foreach { title =>
          view.title.node.setText(title)
          view.add.node.fire()
        }
        open(view) shouldBe "3 open"

        val two = rows(view)(1)
        buttonOf(two, "Done").fire()
        board.tasks(1).done.get shouldBe true
        open(view) shouldBe "2 open"
        two.getPseudoClassStates.contains(PseudoClass.getPseudoClass("done")) shouldBe true
        buttonOf(two, "Reopen") should not be null
        forceCssAndLayout(view.tasks.node)
        two.lookupAll(".text").asScala.collect { case text: Text => text.isStrikethrough }.toSeq should contain(true)

        board.tasks(2).done.set(true)
        open(view) shouldBe "1 open"

        buttonOf(rows(view).head, "Remove").fire()
        board.tasks.snapshot.map(_.title.get) shouldBe Vector("two", "three")
        rows(view).map(titleOf) shouldBe Seq("two", "three")
      }
    }
  }

  it should "ask the server first through TaskSync, whose answers arrive on the FX thread" in {
    val api   = new MemoryTaskApi
    val board = new TaskBoard
    withView(board, (board, ui) => TaskActions.synced(new TaskSync(board, api)(using ui), error => throw error)(using ui)) { view =>
      // The load is the application's step; the board is empty until the server answered on the FX thread.
      runOnFxAndWait() {
        val _ = new TaskSync(board, api)(using FxEnvironment().executionContext).load()
        board.tasks.size shouldBe 0
      }
      runOnFxAndWait() {
        rows(view).map(titleOf) shouldBe Seq("Read the draft", "Write the report")
        open(view) shouldBe "1 open"

        view.title.node.setText("Ship the JavaFX view")
        view.add.node.fire()
        view.title.node.getText shouldBe ""
        board.tasks.size shouldBe 2
      }
      runOnFxAndWait() {
        board.tasks.snapshot.map(task => s"${task.id} ${task.title.get}") shouldBe
          Vector("1 Read the draft", "2 Write the report", "3 Ship the JavaFX view")

        buttonOf(rows(view)(1), "Done").fire()
        buttonOf(rows(view).head, "Remove").fire()
      }
      runOnFxAndWait() {
        board.tasks.snapshot.map(_.id) shouldBe Vector("2", "3")
        rows(view).map(titleOf) shouldBe Seq("Write the report", "Ship the JavaFX view")
        open(view) shouldBe "1 open"
      }
      api.calls shouldBe Seq(
        "GET /api/tasks",
        "POST /api/tasks \"Ship the JavaFX view\"",
        "PUT /api/tasks/2 done=true",
        "DELETE /api/tasks/1"
      )
    }
  }
}

/** The server of the synchronisation scenario, as sample/check's: the trait implemented in memory, answering at once. */
final class MemoryTaskApi extends TaskApi {
  private val stored = mutable.ArrayBuffer(new TaskData("1", "Read the draft", true), new TaskData("2", "Write the report"))
  private var next   = 3
  val calls          = mutable.ArrayBuffer.empty[String]

  private def copy(t: TaskData) = new TaskData(t.id, t.title, t.done)

  def list(): Future[Seq[TaskData]] = synchronized {
    calls += "GET /api/tasks"
    Future.successful(stored.toSeq.map(copy))
  }

  def create(task: TaskData): Future[TaskData] = synchronized {
    calls += s"POST /api/tasks \"${task.title}\""
    val created = new TaskData(next.toString, task.title, task.done)
    next += 1
    stored += created
    Future.successful(copy(created))
  }

  def update(id: String, task: TaskData): Future[TaskData] = synchronized {
    calls += s"PUT /api/tasks/$id done=${task.done}"
    stored.indexWhere(_.id == id) match {
      case -1 => Future.failed(new NoSuchElementException(s"task $id"))
      case i =>
        stored(i) = copy(task)
        Future.successful(copy(task))
    }
  }

  def delete(id: String): Future[Unit] = synchronized {
    calls += s"DELETE /api/tasks/$id"
    stored.filterInPlace(_.id != id)
    Future.unit
  }
}
