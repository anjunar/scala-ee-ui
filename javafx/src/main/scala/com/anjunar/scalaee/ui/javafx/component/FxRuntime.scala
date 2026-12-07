package com.anjunar.scalaee.ui.javafx.component

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.{ownFx, FxEnvironment}
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.javafx.stage.{SceneComponent, StageComponent}
import java.util.Collections
import java.util.concurrent.atomic.{AtomicBoolean, AtomicReference}
import javafx.application.{Application, HostServices}
import javafx.collections.ListChangeListener
import javafx.stage.{Modality, Stage as JfxStage, StageStyle}

import scala.jdk.CollectionConverters.*

private[javafx] final class FxApplicationLauncher extends Application {
  override def start(primaryStage: JfxStage): Unit = {
    FxRuntime.installHostServices(getHostServices)
    val startup = FxRuntime.consumePendingStartup()
    startup(primaryStage)
  }

  override def stop(): Unit = {
    try FxRuntime.unmountAllRootStages()
    finally FxRuntime.clearHostServices()
  }
}

object FxRuntime {

  private val launchedFlag   = new AtomicBoolean(false)
  private val pendingStartup = new AtomicReference[(JfxStage => Unit) | Null](null)
  private val openRootStages =
    Collections.synchronizedSet(new java.util.LinkedHashSet[StageComponent]())

  @volatile private var currentHostServices: Option[HostServices] = None

  def hostServices: Option[HostServices] = currentHostServices

  /** Mounts `component` as the root of a tree without a window of its own: a node that an application places into a
    * scene itself, or a test's tree. Its node has no parent; the tree runs in `environment` (6.6).
    */
  def mountRoot[A <: AbstractComponent](component: A, environment: UiEnvironment = FxEnvironment()): A =
    Runtime.mountRoot(component, new FxRootHost, environment)

  private[javafx] def installHostServices(services: HostServices): Unit =
    currentHostServices = Option(services)

  private[javafx] def clearHostServices(): Unit =
    currentHostServices = None

  private[javafx] def consumePendingStartup(): JfxStage => Unit = {
    val fn = pendingStartup.getAndSet(null)
    if (fn == null) {
      throw new IllegalStateException("FxApplicationLauncher started without a pending launch task.")
    }
    fn
  }

  private[javafx] def unmountAllRootStages(): Unit = {
    val snapshot = openRootStages.synchronized {
      openRootStages.asScala.toVector
    }
    snapshot.reverseIterator.foreach { st =>
      if (!st.isDisposed && st.isBound) {
        Runtime.unmount(st)
      }
    }
    openRootStages.clear()
  }

  /** Launches the JavaFX application (callable once per JVM) and blocks until exit (§3.6). */
  def launch[T](
      title: T,
      width: Double = 960.0,
      height: Double = 640.0,
      stylesheets: Seq[String] = Seq.empty,
      args: Array[String] = Array.empty,
      stageStyle: StageStyle = StageStyle.DECORATED,
      environment: => UiEnvironment = FxEnvironment()
  )(rootFactory: => AbstractComponent)(using tv: FxTextValue[T]): Unit = {
    if (!launchedFlag.compareAndSet(false, true)) {
      throw new IllegalStateException("FxRuntime.launch may only be invoked once per JVM.")
    }

    val startup: JfxStage => Unit = { primaryStage =>
      mountRootStage(primaryStage, title, width, height, stylesheets, stageStyle = stageStyle, environment = environment)(
        rootFactory
      )
    }

    pendingStartup.set(startup)
    Application.launch(classOf[FxApplicationLauncher], args*)
  }

  /** Mounts a root [[StageComponent]] onto an existing `Stage` (useful in `FxRuntime.launch` and in
    * Tier-2 tests). Shows the stage only after composition completes. A `stageStyle` other than the
    * stage's current one is applied with `initStyle` and therefore needs a stage that was never shown.
    * The tree runs in `environment` (6.6): the FX thread's dispatcher, the error handler and the i18n runtime.
    */
  def mountRootStage[T](
      targetStage: JfxStage,
      title: T,
      width: Double = 800.0,
      height: Double = 600.0,
      stylesheets: Seq[String] = Seq.empty,
      show: Boolean = true,
      stageStyle: StageStyle = StageStyle.DECORATED,
      environment: UiEnvironment = FxEnvironment()
  )(rootFactory: => AbstractComponent)(using tv: FxTextValue[T]): StageComponent = {
    if (stageStyle != targetStage.getStyle) targetStage.initStyle(stageStyle)
    lazy val stageComp: StageComponent = new StageComponent(
      existingStage = Some(targetStage),
      onUnmountedCallback = sc => openRootStages.remove(sc)
    )
    openRootStages.add(stageComp)
    Runtime.mountRoot(stageComp, new FxRootHost, environment)
    try {
      StageComponent.stageTitle_=(title)(using stageComp)(using summon, tv)
      DslLayer.renderInto(stageComp) {
        SceneComponent.scene(width, height) { sc ?=>
          if (stylesheets.nonEmpty) {
            sc.stylesheetsProperty.setAll(stylesheets*)
          }
          val root = rootFactory
          Runtime.mount(root, sc)
        }
      }
      if (show) targetStage.show()
      stageComp
    } catch {
      case error: Throwable =>
        openRootStages.remove(stageComp)
        try Runtime.unmount(stageComp)
        catch {
          case cleanup: Throwable =>
            if (cleanup ne error) error.addSuppressed(cleanup)
        }
        throw error
    }
  }

  /** Opens a secondary `Stage` as a Detached Child of `owner` (§3.2, §3.6, §5): inherits the
    * enclosing window as owner, mirrors the enclosing `SceneComponent`'s stylesheets live, and
    * closes/disposes automatically when `owner` unmounts or when the window hides.
    */
  def openStage[T](
      title: T,
      width: Double = 640.0,
      height: Double = 480.0,
      modality: Modality = Modality.NONE,
      stageStyle: StageStyle = StageStyle.DECORATED,
      inheritStylesheets: Boolean = true,
      show: Boolean = true
  )(body: SceneComponent ?=> Unit)(using
      owner: AbstractComponent,
      tv: FxTextValue[T]
  ): StageComponent = {
    val enclosingScene = SceneComponent.enclosing(owner)
    val stageComp      = Runtime.mountDetached(new StageComponent(stageStyle = stageStyle), owner)

    try {
      val st = stageComp.stage
      st.initModality(modality)
      enclosingScene
        .flatMap(sc => Option(sc.scene.getWindow))
        .foreach(st.initOwner)

      StageComponent.stageTitle_=(title)(using stageComp)(using summon, tv)

      DslLayer.renderInto(stageComp) {
        SceneComponent.scene(width, height) { childScene ?=>
          if (inheritStylesheets) {
            enclosingScene.foreach { parentScene =>
              childScene.stylesheetsProperty.setAll(parentScene.stylesheetsProperty)
              val sync: ListChangeListener[String] = _ => {
                if (!childScene.isDisposed) {
                  childScene.stylesheetsProperty.setAll(parentScene.stylesheetsProperty)
                }
              }
              parentScene.stylesheetsProperty.addListener(sync)
              childScene.ownFx(() =>
                parentScene.stylesheetsProperty.removeListener(sync)
              )
            }
          }
          body(using childScene)
        }
      }

      if (show) st.show()
      stageComp
    } catch {
      case error: Throwable =>
        try Runtime.unmount(stageComp)
        catch {
          case cleanup: Throwable =>
            if (cleanup ne error) error.addSuppressed(cleanup)
        }
        throw error
    }
  }
}
