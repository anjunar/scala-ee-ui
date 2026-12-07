package com.anjunar.scalaee.ui.javafx.stage

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.property.javafx.asObservable
import com.anjunar.scalaee.ui.javafx.fx.FxBridgeScope
import com.anjunar.scalaee.ui.javafx.component.FxChildHost
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.component.JfxHostNode
import com.anjunar.scalaee.ui.javafx.fx.FxThreadGuard
import javafx.beans.value.ObservableValue
import javafx.collections.{FXCollections, ListChangeListener, ObservableList}
import javafx.scene.{Group as JfxGroup, Parent, Scene as JfxScene}
import javafx.scene.paint.Paint

import scala.annotation.tailrec
import scala.jdk.CollectionConverters.*

final class SceneHostNode(val scene: JfxScene) extends HostNode {
  override def underlying: JfxScene = scene
}

class SceneComponent(
    initialWidth: Double = -1.0,
    initialHeight: Double = -1.0
) extends AbstractComponent
    with FxChildHost {

  private var placeholderRoot: JfxGroup | Null = null
  private var sceneRef: JfxScene | Null        = null
  private var currentRoot: Parent | Null       = null

  /** Live observable stylesheet list mirrored onto `scene.getStylesheets` and inheritable by
    * Detached Child stages/dialogs (§5).
    */
  val stylesheetsProperty: ObservableList[String] = FXCollections.observableArrayList[String]()

  final def scene: JfxScene = {
    checkAlive("scene")
    Option(sceneRef).getOrElse(
      throw new IllegalStateException("SceneComponent has not been mounted yet.")
    )
  }

  override final def isVirtual: Boolean = false

  override private[ui] final def createHostNode(): HostNode = {
    FxThreadGuard.requireFxThread("Scene creation")
    val placeholder = new JfxGroup()
    placeholderRoot = placeholder
    val created =
      if (initialWidth > 0 && initialHeight > 0)
        new JfxScene(placeholder, initialWidth, initialHeight)
      else
        new JfxScene(placeholder)

    sceneRef = created
    created.getStylesheets.setAll(stylesheetsProperty)

    val syncListener: ListChangeListener[String] = _ => {
      if (!isDisposed && sceneRef != null) {
        sceneRef.getStylesheets.setAll(stylesheetsProperty)
      }
    }
    stylesheetsProperty.addListener(syncListener)
    this.ownFx(() => stylesheetsProperty.removeListener(syncListener))

    new SceneHostNode(created)
  }

  override private[ui] def attachChild(child: HostNode, before: Option[HostNode]): Unit = {
    val sc = scene
    val rootCandidate = child match {
      case jfx: JfxHostNode[?] =>
        jfx.node match {
          case parent: Parent => parent
          case leaf           =>
            throw new IllegalArgumentException(
              s"Scene root must be a javafx.scene.Parent (e.g. VBox, BorderPane, Group), " +
                s"got leaf node '${leaf.getClass.getSimpleName}'."
            )
        }
      case other =>
        throw new IllegalArgumentException(
          s"SceneComponent accepts only a javafx.scene.Parent root, got '${other.underlying.getClass.getSimpleName}'."
        )
    }

    if (currentRoot != null && (currentRoot ne rootCandidate)) {
      throw new IllegalStateException(
        s"Scene already holds root '${currentRoot.getClass.getSimpleName}'."
      )
    }

    currentRoot = rootCandidate
    sc.setRoot(rootCandidate)
  }

  override private[ui] def moveChild(child: HostNode, before: Option[HostNode]): Unit = ()

  override private[ui] def detachChild(child: HostNode): Unit =
    child match {
      case jfx: JfxHostNode[?] if currentRoot eq jfx.node =>
        currentRoot = null
        val ph = placeholderRoot
        if (sceneRef != null && ph != null) {
          // Scene.setRoot(null) throws NullPointerException; restore placeholder Group (§3.2).
          sceneRef.setRoot(ph)
        }
      case _ => ()
    }

  override protected def onDispose(): Unit = {
    super.onDispose()
    if (sceneRef != null && placeholderRoot != null && currentRoot != null) {
      sceneRef.setRoot(placeholderRoot)
    }
    currentRoot = null
    sceneRef = null
    placeholderRoot = null
    stylesheetsProperty.clear()
  }
}

object SceneComponent {

  /** Walks `_parent` (including across Detached Children) to find the nearest enclosing
    * [[SceneComponent]] for automatic stylesheet & owner-window inheritance (§5).
    */
  @tailrec
  def enclosing(component: AbstractComponent): Option[SceneComponent] =
    component match {
      case sc: SceneComponent => Some(sc)
      case other              =>
        other.parent match {
          case Some(next) => enclosing(next)
          case None       => None
        }
    }

  def scene(
      width: Double = -1.0,
      height: Double = -1.0
  )(body: SceneComponent ?=> Unit)(using parent: AbstractComponent): SceneComponent =
    DslLayer.child(new SceneComponent(width, height))(body)

  def stylesheets[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< SceneComponent): Seq[String] =
    ev(scope).stylesheetsProperty.asScala.toVector

  def stylesheets_=[C <: AbstractComponent](values: Seq[String])(using
      scope: C
  )(using ev: C <:< SceneComponent): Unit =
    ev(scope).stylesheetsProperty.setAll(values*)

  /** The same for a holder, through Property's bridge in the component's scope (13.2). */
  def stylesheets_=[C <: AbstractComponent](values: ReadOnlyProperty[? <: Seq[String]])(using
      scope: C
  )(using ev: C <:< SceneComponent): Unit =
    stylesheets_=[C](values.asObservable(using FxBridgeScope.componentScope(using scope)))

  def stylesheets_=[C <: AbstractComponent](values: ObservableValue[? <: Seq[String]])(using
      scope: C
  )(using ev: C <:< SceneComponent): Unit = {
    val sc = ev(scope)
    sc.ownFx {
      values.subscribe { seq =>
        if (!sc.isDisposed) {
          if (seq == null) sc.stylesheetsProperty.clear()
          else sc.stylesheetsProperty.setAll(seq*)
        }
      }
    }
  }

  def fill[C <: AbstractComponent](using
      scope: C
  )(using ev: C <:< SceneComponent): Paint | Null =
    ev(scope).scene.getFill

  def fill_=[C <: AbstractComponent](value: Paint)(using
      scope: C
  )(using ev: C <:< SceneComponent): Unit =
    ev(scope).scene.setFill(value)
}
