package b.pages

import com.anjunar.scalaee.ui.browser.UiBrowser
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.i18n.i18n

/** The plain page with one translatable message (B-UI15): what every page with a text in more than one language links, a
  * chart's own texts among them.
  */
object Main {
  def main(args: Array[String]): Unit = {
    val _ = UiBrowser.render(App.container)(new PageRoot({
      CounterList()
      text(i18n"Hello") {}
    }))
  }
}
