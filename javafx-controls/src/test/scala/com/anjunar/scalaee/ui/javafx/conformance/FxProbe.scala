package com.anjunar.scalaee.ui.javafx.conformance

import com.anjunar.scalaee.property.{Property, ReadOnlyListProperty, Subscription}
import com.anjunar.scalaee.property.javafx.asObservableList
import com.anjunar.scalaee.ui.component.*
import com.anjunar.scalaee.ui.dsl.{DslLayer, DslScopeException}
import com.anjunar.scalaee.ui.javafx.component.{FxRuntime, JfxHostNode}
import com.anjunar.scalaee.ui.javafx.control.button.Button
import com.anjunar.scalaee.ui.javafx.control.data.ListView
import com.anjunar.scalaee.ui.javafx.control.text.{Label, TextField}
import com.anjunar.scalaee.ui.javafx.dsl.EventDsl
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope.componentScope
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.layout.{BorderPane, VBox}
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.testkit.*
import com.anjunar.scalaee.ui.text.TextValue
import javafx.collections.ListChangeListener
import javafx.scene.{Node, Scene, control as jfxc, layout as jfxl}

import scala.collection.mutable
import scala.concurrent.duration.FiniteDuration
import scala.jdk.CollectionConverters.*

// Tier 1 for JavaFX (ARCHITECTURE 18.1, 18.3): the portable scenarios of the test kit on the module's own components, a
// VBox, a Label, a Button, a TextField, a BorderPane and a ListView, in a Scene on the FX thread. The probe reads the
// native tree back from the JavaFX nodes and keeps a journal of the native operations its components perform.

/** The native operations of the probe's components, in the test kit's vocabulary. */
object FxJournal extends Journal:
  private val ops = mutable.ArrayBuffer.empty[String]

  def op(text: String): Unit        = ops += text
  def reset(): Unit                 = ops.clear()
  def mark(): Int                   = ops.length
  def since(mark: Int): Seq[String] = ops.drop(mark).toSeq

/** How the probe reads JavaFX nodes. */
object FxNodes:
  def nodeOf(host: HostNode): Node = host match
    case jfx: JfxHostNode[?] => jfx.node
    case other               => throw new IllegalArgumentException(s"Not a JavaFX node: $other")

  def kind(node: Node): String = node.getClass.getSimpleName

  def text(node: Node): String = node match
    case labeled: jfxc.Labeled           => Option(labeled.getText).getOrElse("")
    case input: jfxc.TextInputControl    => Option(input.getText).getOrElse("")
    case _                               => ""

  def describe(node: Node | Null): String =
    if node == null then "-"
    else
      val shown = text(node)
      if shown.isEmpty then kind(node) else s"${kind(node)}\"$shown\""

  def tree(node: Node): NativeTree = node match
    case pane: jfxl.BorderPane =>
      NativeTree(kind(pane), slots = Seq("top" -> Option(pane.getTop).map(tree), "center" -> Option(pane.getCenter).map(tree)))
    case pane: jfxl.Pane => NativeTree(kind(pane), children = pane.getChildren.asScala.toSeq.map(tree))
    case other           => NativeTree(kind(other), text(other))

/** A container with a list of children: the module's VBox, whose host writes its operations to the journal. */
final class Box extends VBox:
  override protected def createNode(): jfxl.VBox =
    val created = super.createNode()
    FxJournal.op("create VBox")
    created

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    val moving = FxNodes.nodeOf(child).getParent eq node
    super.attachChild(child, before)
    FxJournal.op(s"${if moving then "move" else "attach"} ${FxNodes.describe(FxNodes.nodeOf(child))}")

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    super.moveChild(child, before)
    FxJournal.op(s"move ${FxNodes.describe(FxNodes.nodeOf(child))}")

  override private[ui] def detachChild(child: HostNode): Unit =
    super.detachChild(child)
    FxJournal.op(s"detach ${FxNodes.describe(FxNodes.nodeOf(child))}")

/** One native node that shows a text: the module's Label, its text written through the module's text path. */
final class Leaf extends Label:
  override protected def createNode(): jfxc.Label =
    val created = super.createNode()
    FxJournal.op("create Label")
    created

  def write(text: String): Unit =
    node.setText(text)
    FxJournal.op(s"text \"$text\"")

/** The module's Button: its label is written through the module's text path, its handler is `EventDsl.onAction`. */
final class ProbeButton extends Button:
  override protected def createNode(): jfxc.Button =
    val created = super.createNode()
    FxJournal.op("create Button")
    created

  def write(text: String): Unit =
    node.setText(text)
    FxJournal.op(s"text \"$text\"")

/** The module's TextField as the core's `ValueControl` (9.2): a native edit writes the holder in a batch and marks the
  * control's own write, so that it does not come back to the widget.
  */
final class Field extends TextField with ValueControl[String]:
  val value: Property[String]        = Property("")
  private var toNative: Subscription = Subscription.empty
  private var writing                = false

  override protected def createNode(): jfxc.TextField =
    val created = super.createNode()
    FxJournal.op("create TextField")
    created

  override def compose(): Unit =
    super.compose()
    toNative = own(value.observe(write))
    this.ownFx(node.textProperty().subscribe((_: String, now: String) => if !writing then environment.dispatch(edited(now))))

  private def write(text: String): Unit =
    UiThread.check("TextField.text")(using this)
    val next = if text == null then "" else text
    writing = true
    try node.setText(next)
    finally writing = false
    FxJournal.op(s"text input = \"$next\"")

  /** The control's change event: the value the user left in the widget. */
  private def edited(text: String): Unit =
    value.set(text)
    toNative.skipPending()

/** The module's BorderPane; what its places hold is journaled as `slot`. */
final class Frame extends BorderPane:
  override protected def createNode(): jfxl.BorderPane =
    val created = super.createNode()
    FxJournal.op("create BorderPane")
    created.topProperty().subscribe((_: Node, now: Node) => FxJournal.op(s"slot BorderPane.top = ${FxNodes.describe(now)}"))
    created.centerProperty().subscribe((_: Node, now: Node) => FxJournal.op(s"slot BorderPane.center = ${FxNodes.describe(now)}"))
    created

/** The module's ListView, with a skin that shows `visible` cells from the module's own cell factory. JavaFX's
  * VirtualFlow decides how many cells to make from the layout; this skin drives the cells through the same public calls
  * (`updateListView`, `updateIndex`), with a fixed count, so that a scenario's counts are exact.
  */
final class ProbeList[V](visible: Int) extends ListView[V]:
  override protected def createNode(): jfxc.ListView[V] =
    val created = super.createNode()
    FxJournal.op("create ListView")
    created

  def skin: ProbeListSkin[V] = node.getSkin.asInstanceOf[ProbeListSkin[V]]

final class ProbeListSkin[V](control: jfxc.ListView[V], visible: Int) extends javafx.scene.control.SkinBase[jfxc.ListView[V]](control):
  val cells: IndexedSeq[jfxc.ListCell[V]] = (0 until visible).map { _ =>
    val cell = control.getCellFactory.call(control)
    cell.updateListView(control)
    cell.graphicProperty().subscribe((_: Node, now: Node) => FxJournal.op(s"slot cell.graphic = ${FxNodes.describe(now)}"))
    cell
  }
  getChildren.addAll(cells*)
  scrollTo(0)

  def scrollTo(first: Int): Unit = cells.indices.foreach(i => cells(i).updateIndex(first + i))

  /** The toolkit drops its cells: they leave the scene. */
  def discard(): Unit = getChildren.clear()

/** Records each failure the root's error handler receives, in the journal (T6). */
final class JournalErrors extends UiErrorHandler:
  def handle(error: Throwable, where: String): Unit = FxJournal.op(s"error at $where: ${error.getMessage}")

/** The probe of the JavaFX backend: the scenario's root is a Box, the root of a Scene. */
object FxProbe extends BackendProbe:
  def name: String = "javafx"

  override def reset(): Unit = FxJournal.reset()

  def run(options: RootOptions)(scenario: ProbeDsl ?=> Unit): Unit =
    val dsl = new FxProbeDsl(options)
    scenario(using dsl)

final class FxProbeDsl(options: RootOptions) extends ProbeDsl:
  val dispatcher                 = new ManualDispatcher
  val environment: UiEnvironment = new UiEnvironment(dispatcher, new JournalErrors, options.i18n, options.checkThreads)
  val root: Box                  = FxRuntime.mountRoot(new Box, environment)
  val scene                      = new Scene(root.node)

  def box(body: AbstractComponent ?=> Unit)(using AbstractComponent): AbstractComponent =
    DslLayer.child(new Box)((b: Box) ?=> body(using b))

  def leaf[T](text: T)(using tv: TextValue[T], parent: AbstractComponent): AbstractComponent =
    DslLayer.child(new Leaf) {
      val self = summon[Leaf]
      FxTextValue.applyTo(text)(self.write)(using FxTextValue.core(using tv), self)
    }

  def button[T](text: T)(handler: => Unit)(using tv: TextValue[T], parent: AbstractComponent): AbstractComponent =
    DslLayer.child(new ProbeButton) {
      val self = summon[ProbeButton]
      FxTextValue.applyTo(text)(self.write)(using FxTextValue.core(using tv), self)
      EventDsl.onAction[ProbeButton](_ => handler)(using self)
    }

  def field(source: Property[String])(using AbstractComponent): ValueControl[String] =
    DslLayer.child(new Field)(summon[Field].bindValue(source))

  val slots: Option[SlotProbe] = Some(new SlotProbe:
    def frame(body: AbstractComponent ?=> Unit)(using AbstractComponent): AbstractComponent =
      DslLayer.child(new Frame)((f: Frame) ?=> body(using f))
    def top(body: AbstractComponent ?=> Unit)(using scope: AbstractComponent): AbstractComponent =
      BorderPane.top(body)(using scope, enclosingFrame(scope, "BorderPane.top"))
    def center(body: AbstractComponent ?=> Unit)(using scope: AbstractComponent): AbstractComponent =
      BorderPane.center(body)(using scope, enclosingFrame(scope, "BorderPane.center"))
  )

  /** The frame a place belongs to: through virtual control flow only (8.2, D2). */
  private def enclosingFrame(scope: AbstractComponent, member: String): Frame =
    var cur: AbstractComponent | Null = scope
    while cur != null do
      cur match
        case f: Frame => return f
        case c if !c.isVirtual || c.isInstanceOf[ChildHost] => throw new DslScopeException(member, c, scope)
        case c => cur = c.parent.orNull
    throw new IllegalStateException(s"'$member' outside a frame")

  val cells: Option[CellProbe] = Some(new CellProbe:
    def list[V](items: ReadOnlyListProperty[V], visible: Int, renderer: CellRenderer[V])(using AbstractComponent): AbstractComponent =
      DslLayer.child(new ProbeList[V](visible)) {
        val self = summon[ProbeList[V]]
        val list = items.asObservableList(using componentScope(using self))
        val told: ListChangeListener[V] = _ => FxJournal.op("notify ListView.items")
        list.addListener(told)
        self.ownFx(() => list.removeListener(told))
        self.setItemsList(list)
        self.cells(renderer)
        self.node.setSkin(new ProbeListSkin[V](self.node, visible))
      }
    def scroll(list: AbstractComponent, first: Int): Unit = list.asInstanceOf[ProbeList[?]].skin.scrollTo(first)
    def discard(list: AbstractComponent): Unit             = list.asInstanceOf[ProbeList[?]].skin.discard()
    def cellContents(list: AbstractComponent): Seq[Option[NativeTree]] =
      list.asInstanceOf[ProbeList[?]].skin.cells.map(c => Option(c.getGraphic).map(FxNodes.tree))
  )

  def snapshot(): NativeTree = snapshot(root)

  def snapshot(component: AbstractComponent): NativeTree =
    component.hostNodeOption match
      case Some(node) => FxNodes.tree(FxNodes.nodeOf(node))
      case None       => NativeTree("virtual", children = component.physicalHosts.map(n => FxNodes.tree(FxNodes.nodeOf(n))))

  def activate(component: AbstractComponent): Unit = component.asInstanceOf[ProbeButton].node.fire()

  def edit(control: ValueControl[String], text: String): Unit = control.asInstanceOf[Field].node.setText(text)

  def settle(): Unit = dispatcher.runPending()

  def advance(time: FiniteDuration): Unit = dispatcher.advance(time)

  def offUiThread[A](body: => A): A =
    dispatcher.uiThread = false
    try body
    finally dispatcher.uiThread = true

  def journal: Journal = FxJournal
