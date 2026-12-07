package com.anjunar.scalaee.ui.javafx.stage

import com.anjunar.scalaee.ui.javafx.component.FxChildHost
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.component.{ObservableListChildHost, RegionComponent}
import javafx.css.PseudoClass
import javafx.geometry.{HorizontalDirection, Insets, Pos}
import javafx.scene.Node
import javafx.scene.layout as jfxl
import javafx.stage.{Stage, StageStyle, Window}

import scala.annotation.nowarn

/** OS-specific arrangement and handling of a client-area window header (§3.8). Layouts are
  * exchangeable: applications use [[WindowHeaderLayout.current]] or pass their own.
  */
trait WindowHeaderLayout {

  /** CSS pseudo-class set on the header, e.g. `:windows`, `:macos`, `:linux`. */
  def id: String

  /** Side on which the platform draws the window buttons (close, minimize, maximize). */
  def systemButtons: HorizontalDirection

  /** Alignment of the center section: macOS centers window titles, Windows aligns them left. */
  def centerAlignment: Pos

  /** Preferred height of the system window buttons for a header whose CSS `-fx-min-height` is
    * `headerHeight`; [[WindowHeaderLayout.DefaultButtonHeight]] keeps the platform default.
    */
  def buttonHeight(headerHeight: Double): Double
}

object WindowHeaderLayout {

  /** Platform-default height of the system window buttons (`HeaderBar.USE_DEFAULT_SIZE`). */
  val DefaultButtonHeight: Double = -1.0

  /** Caption buttons on the right, spanning the full header height like Windows 11 applications. */
  case object Windows extends WindowHeaderLayout {
    override val id: String                          = "windows"
    override val systemButtons: HorizontalDirection  = HorizontalDirection.RIGHT
    override val centerAlignment: Pos                = Pos.CENTER_LEFT
    override def buttonHeight(headerHeight: Double): Double = headerHeight
  }

  /** Traffic lights on the left, vertically centered in the header; titles are centered. */
  case object MacOS extends WindowHeaderLayout {
    override val id: String                          = "macos"
    override val systemButtons: HorizontalDirection  = HorizontalDirection.LEFT
    override val centerAlignment: Pos                = Pos.CENTER
    override def buttonHeight(headerHeight: Double): Double = headerHeight
  }

  /** GTK-style header: buttons at the platform's configured side (right by default). */
  case object Linux extends WindowHeaderLayout {
    override val id: String                          = "linux"
    override val systemButtons: HorizontalDirection  = HorizontalDirection.RIGHT
    override val centerAlignment: Pos                = Pos.CENTER
    override def buttonHeight(headerHeight: Double): Double = DefaultButtonHeight
  }

  def forOs(osName: String): WindowHeaderLayout = {
    val name = osName.toLowerCase(java.util.Locale.ROOT)
    if (name.startsWith("mac") || name.startsWith("darwin")) MacOS
    else if (name.startsWith("windows")) Windows
    else Linux
  }

  lazy val current: WindowHeaderLayout = forOs(sys.props.getOrElse("os.name", ""))
}

/** Plain JavaFX window header with three sections (`start`, `center`, `end`) that replaces the
  * native title bar of a [[WindowHeaderBar.stageStyle]] stage (§3.8). With JavaFX preview features
  * enabled it is backed by `javafx.scene.layout.HeaderBar` (native move, double-click, snap layouts
  * and system buttons); otherwise it renders as an ordinary bar below the native title bar.
  *
  * Only the API shared by the JavaFX 25 and 26 previews is used: the three-node constructor and the
  * static `setDragType` / `setPrefButtonHeight` attachments.
  */
@nowarn("cat=deprecation")
final class WindowHeaderBar(val headerLayout: WindowHeaderLayout = WindowHeaderLayout.current) extends jfxl.StackPane {

  /** Whether the JavaFX `HeaderBar` backs this header. */
  val native: Boolean = WindowHeaderBar.nativeAvailable

  val start: jfxl.HBox  = WindowHeaderBar.section("window-header-start", Pos.CENTER_LEFT)
  val center: jfxl.HBox = WindowHeaderBar.section("window-header-center", headerLayout.centerAlignment)
  val end: jfxl.HBox    = WindowHeaderBar.section("window-header-end", Pos.CENTER_RIGHT)

  getStyleClass.add("window-header")
  pseudoClassStateChanged(PseudoClass.getPseudoClass(headerLayout.id), true)
  pseudoClassStateChanged(
    PseudoClass.getPseudoClass(
      if (headerLayout.systemButtons == HorizontalDirection.LEFT) "system-left" else "system-right"
    ),
    true
  )
  pseudoClassStateChanged(PseudoClass.getPseudoClass("native"), native)

  getChildren.add(
    if (native) {
      Seq(start, center, end).foreach(WindowHeaderBar.draggable)
      new jfxl.HeaderBar(start, center, end)
    } else new jfxl.BorderPane(center, null, end, null, start)
  )

  // The CSS min-height of the header drives the height of the system buttons; the rendered height
  // is not used because the header itself grows with the buttons.
  sceneProperty().flatMap(_.windowProperty()).subscribe((window: Window) => syncButtonHeight(window))
  minHeightProperty().subscribe((_: Number) => syncButtonHeight(Option(getScene).map(_.getWindow).orNull))

  // Containers such as DialogPane lay out their header at its preferred height and ignore the
  // minimum; the header must still match the system buttons sized from that minimum.
  override protected def computePrefHeight(width: Double): Double =
    math.max(super.computePrefHeight(width), getMinHeight)

  private def syncButtonHeight(window: Window | Null): Unit =
    window match {
      case stage: Stage if native && stage.getStyle == StageStyle.EXTENDED =>
        val declared = getMinHeight
        val height =
          if (declared > 0) headerLayout.buttonHeight(declared) else WindowHeaderLayout.DefaultButtonHeight
        jfxl.HeaderBar.setPrefButtonHeight(stage, height)
      case _ => ()
    }
}

@nowarn("cat=deprecation")
object WindowHeaderBar {

  /** `true` when the application opted into JavaFX preview features (`-Djavafx.enablePreview=true`),
    * which `HeaderBar` and `StageStyle.EXTENDED` require.
    */
  def nativeAvailable: Boolean = java.lang.Boolean.getBoolean("javafx.enablePreview")

  /** Stage style for windows that carry a [[WindowHeaderBar]]: `EXTENDED` when available, otherwise
    * `DECORATED` so the native title bar stays in place.
    */
  def stageStyle: StageStyle =
    if (nativeAvailable) StageStyle.EXTENDED else StageStyle.DECORATED

  /** Marks a non-interactive node (title label, spacer) as part of the draggable header area. */
  def draggable(node: Node): Unit =
    if (nativeAvailable) jfxl.HeaderBar.setDragType(node, jfxl.HeaderDragType.DRAGGABLE)

  private[stage] def section(styleClass: String, alignment: Pos): jfxl.HBox = {
    val box = new jfxl.HBox()
    box.getStyleClass.add(styleClass)
    box.setAlignment(alignment)
    box.setFillHeight(false)
    box
  }
}

/** DSL wrapper around [[WindowHeaderBar]]; direct children are rejected, content goes into
  * `headerStart { ... }`, `headerCenter { ... }` or `headerEnd { ... }`.
  */
class WindowHeader(layout: WindowHeaderLayout) extends RegionComponent[WindowHeaderBar] with FxChildHost {
  override protected def createNode(): WindowHeaderBar = new WindowHeaderBar(layout)

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    throw new IllegalArgumentException(
      "WindowHeader rejects direct children; mount into headerStart { ... }, headerCenter { ... } or headerEnd { ... }."
    )

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = ()

  override private[ui] def detachChild(child: HostNode): Unit = ()
}

/** Virtual multi-child host that mounts into one section box of a [[WindowHeader]]. */
final class HeaderSection private[stage] (sectionName: String, box: jfxl.HBox)
    extends AbstractComponent
    with FxChildHost {

  override def isVirtual: Boolean                         = true
  override private[ui] def createHostNode(): Null = null

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.attach(box, box.getChildren, child, before, sectionName)

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit =
    ObservableListChildHost.move(box, box.getChildren, child, before, sectionName)

  override private[ui] def detachChild(child: HostNode): Unit =
    ObservableListChildHost.detach(box, box.getChildren, child, sectionName)

  override private[ui] def applyChildMargin(child: Node, margin: Option[Insets]): Unit =
    jfxl.HBox.setMargin(child, margin.orNull)
}

object WindowHeader {
  def windowHeader(layout: WindowHeaderLayout = WindowHeaderLayout.current)(
      body: WindowHeader ?=> Unit
  )(using AbstractComponent): WindowHeader =
    DslLayer.child(new WindowHeader(layout))(body)

  def headerStart(body: AbstractComponent ?=> Unit)(using
      scope: AbstractComponent,
      owner: WindowHeader
  ): HeaderSection = section("WindowHeader.start", _.start)(body)

  def headerCenter(body: AbstractComponent ?=> Unit)(using
      scope: AbstractComponent,
      owner: WindowHeader
  ): HeaderSection = section("WindowHeader.center", _.center)(body)

  def headerEnd(body: AbstractComponent ?=> Unit)(using
      scope: AbstractComponent,
      owner: WindowHeader
  ): HeaderSection = section("WindowHeader.end", _.end)(body)

  private def section(name: String, pick: WindowHeaderBar => jfxl.HBox)(
      body: AbstractComponent ?=> Unit
  )(using scope: AbstractComponent, owner: WindowHeader): HeaderSection = {
    val header = DslLayer.innermostSlotOwner(owner, scope, name)
    DslLayer.child(new HeaderSection(name, pick(header.node)))(body)(using scope)
  }
}
