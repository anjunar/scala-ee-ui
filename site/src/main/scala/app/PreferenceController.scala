package app

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.property.{Subscription, Property, ReadOnlyProperty}
import scala.scalajs.js
import scala.scalajs.js.annotation.JSImport
@js.native
trait PreferenceController extends js.Object {
  def getState(): PreferenceState                                                  = js.native
  def setDesign(value: String): Unit                                               = js.native
  def setColorScheme(value: String): Unit                                          = js.native
  def subscribe(listener: js.Function1[PreferenceState, Unit]): js.Function0[Unit] = js.native
}
