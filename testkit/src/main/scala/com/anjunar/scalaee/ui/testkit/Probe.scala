package com.anjunar.scalaee.ui.testkit

import com.anjunar.scalaee.property.{Property, ReadOnlyListProperty}
import com.anjunar.scalaee.ui.component.{AbstractComponent, CellRenderer, UiEnvironment, ValueControl}
import com.anjunar.scalaee.ui.i18n.I18nRuntime
import com.anjunar.scalaee.ui.text.TextValue

import scala.concurrent.duration.FiniteDuration

// The probe (ARCHITECTURE 18.3): what a backend implements so that the neutral scenarios of 18.2 run on it. Tier 0 runs
// them on the headless backend of this test kit; Tier 1 runs the same scenarios on each real backend through its own
// probe. A scenario asserts what `snapshot()` reads back from the toolkit, so what it checks is what a user would see.

/** A native tree as read back from a toolkit: kinds, texts, named places, children. No identities. */
final case class NativeTree(
    kind: String,
    text: String = "",
    slots: Seq[(String, Option[NativeTree])] = Nil,
    children: Seq[NativeTree] = Nil
):
  def render: String =
    val self = if text.isEmpty then kind else s"$kind\"$text\""
    val places =
      if slots.isEmpty then ""
      else slots.map((name, value) => s"$name: ${value.fold("-")(_.render)}").mkString("{", ", ", "}")
    val kids = if children.isEmpty then "" else children.map(_.render).mkString("[", ", ", "]")
    self + places + kids

  /** The texts of the children. */
  def texts: Seq[String] = children.map(_.text)

  override def toString: String = render

/** How a root of a scenario is set up. */
final case class RootOptions(i18n: I18nRuntime = I18nRuntime.Identity, checkThreads: Boolean = true)

/** The native operations as the backend performed them, in one vocabulary: `create`, `attach`, `move`, `detach`,
  * `text`, `slot`, `adopt` and the backend's own.
  */
trait Journal:
  def mark(): Int
  def since(mark: Int): Seq[String]
  def count(mark: Int, prefix: String): Int = since(mark).count(_.startsWith(prefix))

trait BackendProbe:
  def name: String

  /** Called before each scenario. */
  def reset(): Unit = ()

  /** Runs a scenario on the backend's UI thread, in a fresh root that is a container with a list of children. */
  def run(options: RootOptions = RootOptions())(scenario: ProbeDsl ?=> Unit): Unit

trait ProbeDsl:
  /** The scenario's root, a container with a list of children. */
  def root: AbstractComponent
  def environment: UiEnvironment

  /** The root as the component in scope: `import probe.{*, given}`. */
  given rootScope: AbstractComponent = root

  /** A container with a list of children. */
  def box(body: AbstractComponent ?=> Unit)(using AbstractComponent): AbstractComponent

  /** One native node that shows a text. */
  def leaf[T](text: T)(using TextValue[T], AbstractComponent): AbstractComponent

  /** A node with a text and a primary event. */
  def button[T](text: T)(handler: => Unit)(using TextValue[T], AbstractComponent): AbstractComponent

  /** A control that edits a text, bound both ways to `source` (9.2). */
  def field(source: Property[String])(using AbstractComponent): ValueControl[String]

  /** A container with named places, where the toolkit has one. */
  def slots: Option[SlotProbe]

  /** A virtualised list, where the toolkit has one. */
  def cells: Option[CellProbe]

  /** The native tree below the root, read back from the toolkit. */
  def snapshot(): NativeTree

  /** The native tree of one component. */
  def snapshot(component: AbstractComponent): NativeTree

  /** The toolkit's primary event on that node. */
  def activate(component: AbstractComponent): Unit

  /** The user types `text` into the control. */
  def edit(control: ValueControl[String], text: String): Unit

  /** Runs until the UI thread has nothing left to do now. */
  def settle(): Unit

  /** Lets `time` pass: virtual time where the backend has it. */
  def advance(time: FiniteDuration): Unit

  /** Runs `body` as if on another thread than the UI thread. */
  def offUiThread[A](body: => A): A

  /** The native operations since a mark. */
  def journal: Journal

trait SlotProbe:
  def frame(body: AbstractComponent ?=> Unit)(using AbstractComponent): AbstractComponent
  def top(body: AbstractComponent ?=> Unit)(using AbstractComponent): AbstractComponent
  def center(body: AbstractComponent ?=> Unit)(using AbstractComponent): AbstractComponent

trait CellProbe:
  def list[V](items: ReadOnlyListProperty[V], visible: Int, renderer: CellRenderer[V])(using AbstractComponent): AbstractComponent

  /** The toolkit scrolls the list so that its cells show the items from `first` on. */
  def scroll(list: AbstractComponent, first: Int): Unit

  /** The toolkit discards the list's cells. */
  def discard(list: AbstractComponent): Unit

  /** The native trees of the cells' places. */
  def cellContents(list: AbstractComponent): Seq[Option[NativeTree]]
