package example

import com.anjunar.scalaee.ui.javafx.component.FxRuntime

object Main {
  def main(args: Array[String]): Unit =
    FxRuntime.launch("Counter", width = 360, height = 200, args = args)(new Counter)
}
