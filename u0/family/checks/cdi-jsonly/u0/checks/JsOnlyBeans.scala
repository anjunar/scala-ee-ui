package u0.checks

import com.anjunar.scalaee.cdi.context.{ApplicationScoped, Dependent}
import com.anjunar.scalaee.cdi.inject.{Produces, Singleton}
import com.anjunar.scalaee.cdi.se.SeContainerInitializer
import org.scalajs.dom
import ui.core.component.AbstractComponent
import ui.core.context.ClientDevice
import ui.core.di.Context

// A-U6: beans whose signatures reach libraries that exist for Scala.js only: scalajs-ui 1.1.7 (com.anjunar, no JVM
// artifact) and scalajs-dom (org.scala-js, no JVM artifact). `cdiValidate` of this module answers whether the check
// accepts them.

@Singleton object Platform:
  @Produces def device: ClientDevice = ClientDevice.Desktop
  @Produces def storage: dom.Storage = dom.window.localStorage

trait LayoutService:
  def columns: Int

/** An injection point of a type from scalajs-ui. */
@ApplicationScoped class Layout(device: ClientDevice) extends LayoutService:
  def columns: Int = if device == ClientDevice.Mobile then 1 else 3

trait PreferenceStore:
  def get(key: String): Option[String]

/** An injection point of a JavaScript type from scalajs-dom. */
@ApplicationScoped class Preferences(storage: dom.Storage) extends PreferenceStore:
  def get(key: String): Option[String] = Option(storage.getItem(key))

/** A method and a field whose types come from scalajs-ui and scalajs-dom. */
@Dependent class Mounter(layout: LayoutService):
  val theme: Context[String] = Context.create("theme")
  def describe(component: AbstractComponent, element: dom.Element): String =
    s"${component.getClass.getSimpleName} in ${element.tagName}, ${layout.columns} columns"

object Main:
  def main(args: Array[String]): Unit =
    val container = SeContainerInitializer().initialize()
    try println(container.select[LayoutService].get.columns)
    finally container.close()
