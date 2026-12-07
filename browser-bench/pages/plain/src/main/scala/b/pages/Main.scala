package b.pages

import com.anjunar.scalaee.ui.browser.UiBrowser

/** P0: a counter and a list (B-U1b's base). */
object Main {
  def main(args: Array[String]): Unit = {
    val _ = UiBrowser.render(App.container)(new PageRoot(CounterList()))
  }
}
