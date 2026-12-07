package u0.pages

import com.anjunar.scalaee.ui.u0.dom.Browser

/** P0: a counter and a list. */
object Main:
  def main(args: Array[String]): Unit =
    val _ = Browser.mount(App.container)(CounterList())
