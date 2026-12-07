package example

import com.anjunar.scalaee.ui.browser.UiBrowser
import org.scalajs.dom

object Main {
  def main(args: Array[String]): Unit =
    UiBrowser.render(dom.document.getElementById("root"))(new Counter)
}
