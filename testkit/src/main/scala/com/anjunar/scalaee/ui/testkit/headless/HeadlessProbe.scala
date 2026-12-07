package com.anjunar.scalaee.ui.testkit.headless

import com.anjunar.scalaee.property.{Property, ReadOnlyListProperty}
import com.anjunar.scalaee.ui.component.*
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.testkit.*
import com.anjunar.scalaee.ui.text.TextValue

import scala.collection.mutable
import scala.concurrent.duration.FiniteDuration

/** Records each failure the root's error handler receives, in the journal and in a list (T6). */
final class RecordingErrors extends UiErrorHandler:
  val received = mutable.ArrayBuffer.empty[(String, String)]
  def handle(error: Throwable, where: String): Unit =
    received += where -> String.valueOf(error.getMessage)
    Headless.op(s"error at $where: ${error.getMessage}")

/** The probe of the headless backend (18.3): Tier 0. */
object HeadlessProbe extends BackendProbe:
  def name: String = "headless"

  override def reset(): Unit = Headless.reset()

  def run(options: RootOptions)(scenario: ProbeDsl ?=> Unit): Unit =
    val dsl = new HeadlessProbeDsl(options)
    scenario(using dsl)

  /** The journal of the headless backend. */
  object journal extends Journal:
    def mark(): Int                   = Headless.mark()
    def since(mark: Int): Seq[String] = Headless.since(mark)

  def tree(node: HNode): NativeTree =
    NativeTree(
      node.kind,
      node.text,
      node.slotNames.indices.map(i => node.slotNames(i) -> Option(node.slotValues(i)).map(tree)),
      node.kids.map(tree)
    )

final class HeadlessProbeDsl(options: RootOptions) extends ProbeDsl:
  val dispatcher                  = new ManualDispatcher
  val errors                      = new RecordingErrors
  val environment: UiEnvironment  = new UiEnvironment(dispatcher, errors, options.i18n, options.checkThreads)
  val screen                      = new Screen
  val root: Box                   = DslLayer.root(new Box, screen, environment) {}

  def box(body: AbstractComponent ?=> Unit)(using AbstractComponent): AbstractComponent =
    DslLayer.child(new Box)((b: Box) ?=> body(using b))

  def leaf[T](text: T)(using tv: TextValue[T], parent: AbstractComponent): AbstractComponent =
    com.anjunar.scalaee.ui.testkit.headless.leaf(text)

  def button[T](text: T)(handler: => Unit)(using tv: TextValue[T], parent: AbstractComponent): AbstractComponent =
    com.anjunar.scalaee.ui.testkit.headless.button(text)(onActivate(handler))

  def field(source: Property[String])(using AbstractComponent): ValueControl[String] =
    com.anjunar.scalaee.ui.testkit.headless.field(summon[Field].bindValue(source))

  val slots: Option[SlotProbe] = Some(new SlotProbe:
    def frame(body: AbstractComponent ?=> Unit)(using AbstractComponent): AbstractComponent =
      DslLayer.child(new Frame)((f: Frame) ?=> body(using f))
    def top(body: AbstractComponent ?=> Unit)(using scope: AbstractComponent): AbstractComponent =
      slot("top", body)
    def center(body: AbstractComponent ?=> Unit)(using scope: AbstractComponent): AbstractComponent =
      slot("center", body)
    private def slot(name: String, body: AbstractComponent ?=> Unit)(using scope: AbstractComponent): AbstractComponent =
      val owner = enclosingFrame(scope, name)
      DslLayer.child(owner.slot(name))(body)
  )

  /** The frame a slot factory belongs to: through virtual control flow only (8.2, D2). */
  private def enclosingFrame(scope: AbstractComponent, member: String): Frame =
    var cur: AbstractComponent | Null = scope
    while cur != null do
      cur match
        case f: Frame => return DslLayer.innermostSlotOwner(f, scope, member)
        case c if !c.isVirtual || c.isInstanceOf[ChildHost] =>
          throw new com.anjunar.scalaee.ui.dsl.DslScopeException(member, c, scope)
        case c => cur = c.parent.orNull
    throw new IllegalStateException(s"'$member' outside a frame")

  val cells: Option[CellProbe] = Some(new CellProbe:
    def list[V](items: ReadOnlyListProperty[V], visible: Int, renderer: CellRenderer[V])(using AbstractComponent): AbstractComponent =
      DslLayer.child(new HList[V](items, visible))(summon[HList[V]].install(renderer))
    def scroll(list: AbstractComponent, first: Int): Unit = list.asInstanceOf[HList[?]].scrollTo(first)
    def discard(list: AbstractComponent): Unit             = list.asInstanceOf[HList[?]].discardCells()
    def cellContents(list: AbstractComponent): Seq[Option[NativeTree]] =
      list.asInstanceOf[HList[?]].cells.map(c => Option(c.slot("graphic")).map(HeadlessProbe.tree))
  )

  def snapshot(): NativeTree = HeadlessProbe.tree(root.node)

  def snapshot(component: AbstractComponent): NativeTree =
    component.hostNodeOption match
      case Some(node) => HeadlessProbe.tree(node.asInstanceOf[HNode])
      case None       => NativeTree("virtual", children = component.physicalHosts.map(n => HeadlessProbe.tree(n.asInstanceOf[HNode])))

  def activate(component: AbstractComponent): Unit = component.asInstanceOf[Button].activate()

  def edit(control: ValueControl[String], text: String): Unit = control.asInstanceOf[Field].edit(text)

  def settle(): Unit = dispatcher.runPending()

  def advance(time: FiniteDuration): Unit = dispatcher.advance(time)

  def offUiThread[A](body: => A): A =
    dispatcher.uiThread = false
    try body
    finally dispatcher.uiThread = true

  def journal: Journal = HeadlessProbe.journal
